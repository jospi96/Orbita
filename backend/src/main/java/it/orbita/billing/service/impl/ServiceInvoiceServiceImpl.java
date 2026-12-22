package it.orbita.billing.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.BillingSettingsRepository;
import it.orbita.billing.dto.DocumentSummaryResponse;
import it.orbita.billing.dto.IssuedDocument;
import it.orbita.billing.dto.RecipientDto;
import it.orbita.billing.dto.ServiceInvoiceRequest;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.entity.DocumentLine;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.entity.VatSummary;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.service.ServiceInvoiceService;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class ServiceInvoiceServiceImpl implements ServiceInvoiceService {

    private static final String BANK_TRANSFER = "MP05";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int CENTS = 2;

    private final BillingSettingsRepository settings;
    private final BillingDocumentRepository documents;
    private final DocumentIssuerServiceImpl issuer;
    private final DocumentAmountServiceImpl amounts;

    ServiceInvoiceServiceImpl(
            BillingSettingsRepository settings,
            BillingDocumentRepository documents,
            DocumentIssuerServiceImpl issuer,
            DocumentAmountServiceImpl amounts) {
        this.settings = settings;
        this.documents = documents;
        this.issuer = issuer;
        this.amounts = amounts;
    }

    @Override
    public boolean configured() {
        return settings.findFirstByOrderByCreatedAtAsc().isPresent();
    }

    @Override
    public LocalDate today() {
        return issuer.today();
    }

    @Override
    @Transactional
    public IssuedDocument issue(ServiceInvoiceRequest request) {
        BillingSettings current = lockSettings();
        Recipient recipient = recipient(request.customer());
        ServiceInvoiceRequest.Vat vat = request.vat();
        if (vat.rate().signum() == 0 && vat.nature() == null) {
            throw new BusinessRuleException(BillingErrorCode.INVALID_SETTINGS, "Con IVA a zero serve il codice natura");
        }
        List<DocumentLine> lines = request.lines().stream()
                .map(line -> new DocumentLine(
                        line.description(),
                        line.quantity(),
                        line.unit(),
                        line.unitPrice(),
                        vat.rate(),
                        line.purchaseOrder()))
                .toList();
        BigDecimal taxable = lines.stream()
                .map(DocumentLine::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(CENTS, RoundingMode.HALF_UP);
        if (taxable.signum() <= 0) {
            throw new BusinessRuleException(BillingErrorCode.EMPTY_INVOICE, "Non c'e' nessun importo da fatturare");
        }
        BigDecimal tax = taxable.multiply(vat.rate()).divide(HUNDRED, CENTS, RoundingMode.HALF_UP);
        boolean taxed = vat.rate().signum() > 0;
        List<VatSummary> summary = List.of(new VatSummary(
                vat.rate(), false, taxed ? null : vat.nature(), taxed ? null : vat.note(), taxable, tax));
        return issued(issuer.issue(
                current,
                null,
                DocumentType.INVOICE,
                new BillingDocument.Origin("service:" + UUID.randomUUID(), null, null, request.subject(), null, null),
                recipient,
                new BillingDocument.Content(
                        lines,
                        summary,
                        BANK_TRANSFER,
                        null,
                        amounts.stampDuty(summary, current),
                        request.dueOn(),
                        current.getIban())));
    }

    @Override
    @Transactional
    public IssuedDocument reverse(UUID invoiceId, String reason) {
        BillingSettings current = lockSettings();
        BillingDocument invoice =
                documents.lockById(invoiceId).orElseThrow(() -> new ResourceNotFoundException("Fattura", invoiceId));
        if (invoice.getSdiStatus() == SdiStatus.REJECTED) {
            throw new InvalidStateException(
                    BillingErrorCode.DOCUMENT_STATE,
                    "La fattura " + invoice.getNumber()
                            + " e' stata scartata dallo SDI: va corretta e rimandata, non stornata");
        }
        String key = "reverse:" + invoiceId;
        if (documents.existsBySourceKey(key)) {
            throw new InvalidStateException(
                    BillingErrorCode.DOCUMENT_STATE, "La fattura " + invoice.getNumber() + " e' gia' stornata");
        }
        return issued(issuer.issue(
                current,
                null,
                DocumentType.CREDIT_NOTE,
                new BillingDocument.Origin(
                        key, null, null, "Storno della fattura " + invoice.getNumber(), null, invoice),
                invoice.getRecipient(),
                new BillingDocument.Content(
                        invoice.getLines(),
                        invoice.getVatSummary(),
                        invoice.getPaymentCode(),
                        reason,
                        invoice.getStampDuty(),
                        null,
                        null)));
    }

    @Override
    public List<DocumentSummaryResponse> find(Collection<UUID> ids) {
        return documents.findAllById(ids).stream()
                .map(BillingDocumentServiceImpl::toSummary)
                .toList();
    }

    private BillingSettings lockSettings() {
        return settings.lock()
                .orElseThrow(() -> new BusinessRuleException(
                        BillingErrorCode.NOT_CONFIGURED, "Prima compila i dati fiscali dell'azienda"));
    }

    private static Recipient recipient(ServiceInvoiceRequest.Party party) {
        return DocumentIssuerServiceImpl.recipient(new RecipientDto(
                party.name(),
                party.taxCode(),
                party.vatId(),
                party.sdiCode(),
                party.pec(),
                new AddressDto(party.line(), party.postalCode(), party.city(), party.province(), party.country())));
    }

    private static IssuedDocument issued(BillingDocument document) {
        return new IssuedDocument(
                document.getId(),
                document.getNumber(),
                document.getIssueDate(),
                document.getTaxable(),
                document.getTotal());
    }
}
