package it.orbita.billing.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.DocumentSeriesRepository;
import it.orbita.billing.dto.RecipientDto;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.entity.DocumentSeries;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.entity.Seller;
import it.orbita.billing.entity.VatSummary;
import it.orbita.billing.event.InvoiceIssued;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.DocumentType;
import it.orbita.billing.spi.EInvoiceProvider;
import it.orbita.billing.util.FatturaPaXml;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.InvoiceResponse;
import it.orbita.ecommerce.dto.OrderBillingData;
import it.orbita.ecommerce.dto.RefundBillingData;
import it.orbita.ecommerce.service.OrderBillingService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Strings;
import it.orbita.shared.util.TaxIds;

/**
 * Emette fatture e note di credito. Chi chiama tiene bloccate le impostazioni dell'azienda, cosi' la
 * numerazione e' continua: se l'emissione fallisce la transazione annulla anche il numero.
 */
@Service
class DocumentIssuerServiceImpl {

    static final ZoneId ZONE = ZoneId.of("Europe/Rome");

    private static final Map<String, String> PAYMENT_CODES = Map.of(
            "PAYMENT_BANK_TRANSFER", "MP05",
            "PAYMENT_CASH_ON_DELIVERY", "MP01");
    private static final String CARD = "MP08";

    private final BillingDocumentRepository documents;
    private final DocumentSeriesRepository series;
    private final DocumentAmountServiceImpl amounts;
    private final SdiProviderServiceImpl providers;
    private final OrderBillingService orders;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    DocumentIssuerServiceImpl(
            BillingDocumentRepository documents,
            DocumentSeriesRepository series,
            DocumentAmountServiceImpl amounts,
            SdiProviderServiceImpl providers,
            OrderBillingService orders,
            ApplicationEventPublisher events,
            Clock clock) {
        this.documents = documents;
        this.series = series;
        this.amounts = amounts;
        this.providers = providers;
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    static String orderKey(UUID orderId) {
        return "order:" + orderId;
    }

    static String refundKey(UUID refundId) {
        return "refund:" + refundId;
    }

    LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZONE);
    }

    BillingDocument invoice(BillingSettings settings, OrderBillingData order, Recipient recipient) {
        BigDecimal gross = DocumentAmountServiceImpl.toEuro(order, order.total());
        List<VatSummary> summary = amounts.summarize(order.vat(), gross, settings);
        return issue(
                settings,
                order.storefrontId(),
                DocumentType.INVOICE,
                new BillingDocument.Origin(
                        orderKey(order.orderId()), order.orderId(), order.number(), null, null, null),
                recipient,
                new BillingDocument.Content(
                        amounts.invoiceLines(order, gross, summary),
                        summary,
                        paymentCode(order),
                        null,
                        amounts.stampDuty(summary, settings),
                        null,
                        null));
    }

    BillingDocument creditNote(
            BillingSettings settings, OrderBillingData order, RefundBillingData refund, BillingDocument invoice) {
        BigDecimal gross = DocumentAmountServiceImpl.toEuro(order, refund.amount());
        List<VatSummary> summary = amounts.summarize(refund.vat(), gross, settings);
        String reason = refund.reason();
        return issue(
                settings,
                order.storefrontId(),
                DocumentType.CREDIT_NOTE,
                new BillingDocument.Origin(
                        refundKey(refund.refundId()),
                        order.orderId(),
                        order.number(),
                        null,
                        refund.refundId(),
                        invoice),
                invoice.getRecipient(),
                new BillingDocument.Content(
                        amounts.refundLines(order.number(), summary),
                        summary,
                        paymentCode(order),
                        reason == null || reason.length() <= 200 ? reason : reason.substring(0, 200),
                        amounts.stampDuty(summary, settings),
                        null,
                        null));
    }

    /** {@code storefrontId} nullo = il sezionale valido per tutte le insegne. */
    BillingDocument issue(
            BillingSettings settings,
            @Nullable UUID storefrontId,
            DocumentType type,
            BillingDocument.Origin origin,
            Recipient recipient,
            BillingDocument.Content content) {
        LocalDate date = today();
        DocumentSeries numbering = seriesFor(type, storefrontId);
        BillingDocument document = new BillingDocument(
                new BillingDocument.Header(type, numbering.getId(), numbering.next(date.getYear()), date),
                origin,
                settings.getSeller(),
                recipient,
                content);
        prepareFile(document, settings);
        documents.saveAndFlush(document);
        events.publishEvent(new InvoiceIssued(
                TenantContext.require(),
                document.getId(),
                type,
                document.getNumber(),
                document.getOrderId(),
                document.getTotal()));
        if (document.getOrderId() != null) {
            orders.announceDocument(document.getOrderId(), type == DocumentType.CREDIT_NOTE, document.getNumber());
        }
        return document;
    }

    /** Scrive il file con un nuovo progressivo e, se l'invio e' automatico, lo mette in coda. */
    void prepareFile(BillingDocument document, BillingSettings settings) {
        Optional<EInvoiceProvider> provider = providers.active().map(SdiProviderServiceImpl.ActiveProvider::provider);
        Seller seller = document.getSeller();
        String own = seller.getTaxCode() == null ? seller.getVatId() : seller.getTaxCode();
        String transmitter = provider.map(EInvoiceProvider::transmitterId).orElse(own);
        String progressive = settings.nextTransmission();
        Instant sendAt = settings.isAutoSend() && provider.isPresent() ? clock.instant() : null;
        document.attachFile(
                "IT" + transmitter + "_" + progressive + ".xml",
                transmitter,
                FatturaPaXml.write(document, new FatturaPaXml.Transmission(transmitter, progressive)),
                sendAt);
    }

    private DocumentSeries seriesFor(DocumentType type, @Nullable UUID storefrontId) {
        List<DocumentSeries> candidates = series.findAllByOrderByTypeAscNameAsc().stream()
                .filter(item -> item.getType() == type)
                .toList();
        return candidates.stream()
                .filter(item -> storefrontId != null && storefrontId.equals(item.getStorefrontId()))
                .findFirst()
                .or(() -> candidates.stream()
                        .filter(item -> item.getStorefrontId() == null)
                        .findFirst())
                .orElseThrow(() -> new BusinessRuleException(
                        BillingErrorCode.INVALID_SERIES, "Manca un sezionale per: " + type.label()));
    }

    private static String paymentCode(OrderBillingData order) {
        return PAYMENT_CODES.getOrDefault(order.paymentMethod(), CARD);
    }

    /** Controlla i dati del cliente prima di usare un numero: lo SDI scarterebbe il file. */
    static Recipient recipient(RecipientDto dto) {
        AddressDto address = dto.address();
        boolean italian = address.country().equals("IT");
        String taxCode = normalize(dto.taxCode());
        String vatId = normalize(dto.vatId());
        if (italian) {
            if (taxCode == null && vatId == null) {
                throw invalid("Serve il codice fiscale o la partita IVA del cliente");
            }
            if (vatId != null && !TaxIds.isVatId(vatId)) {
                throw invalid("La partita IVA del cliente non e' valida: " + vatId);
            }
            if (taxCode != null && !TaxIds.isTaxCode(taxCode)) {
                throw invalid("Il codice fiscale del cliente non e' valido: " + taxCode);
            }
            if (!address.postalCode().trim().matches("\\d{5}")) {
                throw invalid("Il CAP del cliente deve avere 5 cifre");
            }
        }
        return new Recipient(
                dto.name().trim(),
                taxCode,
                vatId,
                normalize(dto.sdiCode()),
                Strings.trimToNull(dto.pec()),
                new Recipient.Address(
                        address.line().trim(),
                        address.postalCode().trim(),
                        address.city().trim(),
                        Strings.trimToNull(address.province()),
                        address.country()));
    }

    static RecipientDto fromCheckout(InvoiceResponse invoice) {
        return new RecipientDto(
                invoice.name(),
                invoice.taxCode(),
                invoice.vatId(),
                invoice.sdiCode(),
                invoice.pec(),
                invoice.address());
    }

    private static @Nullable String normalize(@Nullable String code) {
        String value = Strings.trimToNull(code);
        return value == null ? null : TaxIds.normalize(value);
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(BillingErrorCode.INVALID_RECIPIENT, message);
    }
}
