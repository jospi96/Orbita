package it.orbita.billing.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.BillingIssueRepository;
import it.orbita.billing.dao.BillingSettingsRepository;
import it.orbita.billing.dao.ReceiptEntryRepository;
import it.orbita.billing.dto.IssueInvoiceRequest;
import it.orbita.billing.dto.RecipientDto;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.entity.ReceiptEntry;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.entity.VatSummary;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.ReceiptKind;
import it.orbita.ecommerce.dto.OrderBillingData;
import it.orbita.ecommerce.dto.RefundBillingData;
import it.orbita.ecommerce.service.OrderBillingService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Decide che cosa registrare per una vendita o un rimborso. Va usato in una transazione dell'azienda. */
@Service
class SaleLedgerServiceImpl {

    private final BillingSettingsRepository settings;
    private final BillingDocumentRepository documents;
    private final ReceiptEntryRepository receipts;
    private final BillingIssueRepository issues;
    private final OrderBillingService orders;
    private final DocumentIssuerServiceImpl issuer;
    private final DocumentAmountServiceImpl amounts;

    SaleLedgerServiceImpl(
            BillingSettingsRepository settings,
            BillingDocumentRepository documents,
            ReceiptEntryRepository receipts,
            BillingIssueRepository issues,
            OrderBillingService orders,
            DocumentIssuerServiceImpl issuer,
            DocumentAmountServiceImpl amounts) {
        this.settings = settings;
        this.documents = documents;
        this.receipts = receipts;
        this.issues = issues;
        this.orders = orders;
        this.issuer = issuer;
        this.amounts = amounts;
    }

    /** Fattura se il cliente l'ha chiesta, altrimenti corrispettivo. Senza dati fiscali non fa nulla. */
    void sale(UUID orderId) {
        settings.lock().ifPresent(current -> sale(current, orders.order(orderId)));
    }

    private void sale(BillingSettings current, OrderBillingData order) {
        String key = DocumentIssuerServiceImpl.orderKey(order.orderId());
        if (order.total().signum() == 0 || documents.existsBySourceKey(key) || receipts.existsBySourceKey(key)) {
            return;
        }
        if (order.invoice() != null) {
            issuer.invoice(
                    current,
                    order,
                    DocumentIssuerServiceImpl.recipient(DocumentIssuerServiceImpl.fromCheckout(order.invoice())));
        } else if (current.isReceiptsEnabled()) {
            BigDecimal gross = DocumentAmountServiceImpl.toEuro(order, order.total());
            receipts.save(new ReceiptEntry(
                    key,
                    ReceiptKind.SALE,
                    day(order.paidAt()),
                    order.orderId(),
                    order.number(),
                    amounts.summarize(order.vat(), gross, current)));
        }
    }

    /** Nota di credito se la vendita ha una fattura, altrimenti corrispettivo negativo. */
    void refund(UUID orderId, UUID refundId) {
        settings.lock().ifPresent(current -> {
            OrderBillingData order = orders.order(orderId);
            // Il rimborso puo' arrivare prima dell'incasso: gli eventi non hanno un ordine garantito.
            sale(current, order);
            refund(current, order, orders.refund(refundId));
        });
    }

    private void refund(BillingSettings current, OrderBillingData order, RefundBillingData refund) {
        String key = DocumentIssuerServiceImpl.refundKey(refund.refundId());
        if (documents.existsBySourceKey(key)) {
            return;
        }
        String orderKey = DocumentIssuerServiceImpl.orderKey(order.orderId());
        Optional<BillingDocument> invoice = documents.findBySourceKey(orderKey);
        if (invoice.isPresent()) {
            issuer.creditNote(current, order, refund, invoice.get());
        } else if (receipts.existsBySourceKey(orderKey) && !receipts.existsBySourceKey(key)) {
            BigDecimal gross = DocumentAmountServiceImpl.toEuro(order, refund.amount());
            receipts.save(new ReceiptEntry(
                    key,
                    ReceiptKind.REFUND,
                    day(refund.refundedAt()),
                    order.orderId(),
                    order.number(),
                    amounts.summarize(refund.vat(), gross, current).stream()
                            .map(VatSummary::negated)
                            .toList()));
        }
    }

    /**
     * Fattura chiesta dopo l'acquisto: storna quello che era nel registro dei corrispettivi, emette la
     * fattura intera e una nota di credito per ogni rimborso gia' fatto.
     */
    BillingDocument invoiceLater(IssueInvoiceRequest request) {
        BillingSettings current = settings.lock()
                .orElseThrow(() -> new BusinessRuleException(
                        BillingErrorCode.NOT_CONFIGURED, "Prima compila i dati fiscali dell'azienda"));
        OrderBillingData order = orders.findByNumber(request.orderNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", request.orderNumber()));
        if (order.paidAt() == null || order.total().signum() == 0) {
            throw new BusinessRuleException(
                    BillingErrorCode.ORDER_NOT_PAID, "L'ordine " + order.number() + " non e' stato incassato");
        }
        if (documents.existsBySourceKey(DocumentIssuerServiceImpl.orderKey(order.orderId()))) {
            throw new BusinessRuleException(
                    BillingErrorCode.ALREADY_INVOICED, "L'ordine " + order.number() + " ha gia' una fattura");
        }
        RecipientDto requested = request.recipient();
        if (requested == null && order.invoice() != null) {
            requested = DocumentIssuerServiceImpl.fromCheckout(order.invoice());
        }
        if (requested == null) {
            throw new BusinessRuleException(
                    BillingErrorCode.INVALID_RECIPIENT, "Mancano i dati di fatturazione del cliente");
        }
        Recipient recipient = DocumentIssuerServiceImpl.recipient(requested);
        for (ReceiptEntry entry : receipts.findByOrderIdOrderByCreatedAtAsc(order.orderId())) {
            receipts.save(new ReceiptEntry(
                    "invoiced:" + entry.getId(),
                    ReceiptKind.INVOICED,
                    issuer.today(),
                    order.orderId(),
                    order.number(),
                    entry.getVatSummary().stream().map(VatSummary::negated).toList()));
        }
        BillingDocument invoice = issuer.invoice(current, order, recipient);
        orders.refunds(order.orderId()).forEach(refund -> refund(current, order, refund));
        issues.deleteByOrderId(order.orderId());
        return invoice;
    }

    private LocalDate day(@Nullable Instant instant) {
        return instant == null ? issuer.today() : LocalDate.ofInstant(instant, DocumentIssuerServiceImpl.ZONE);
    }
}
