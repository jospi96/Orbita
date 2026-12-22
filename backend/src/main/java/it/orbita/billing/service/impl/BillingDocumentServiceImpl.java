package it.orbita.billing.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.BillingIssueRepository;
import it.orbita.billing.dao.BillingSettingsRepository;
import it.orbita.billing.dao.ReceiptEntryRepository;
import it.orbita.billing.dto.BillingFile;
import it.orbita.billing.dto.DocumentLineResponse;
import it.orbita.billing.dto.DocumentPageResponse;
import it.orbita.billing.dto.DocumentQuery;
import it.orbita.billing.dto.DocumentResponse;
import it.orbita.billing.dto.DocumentSummaryResponse;
import it.orbita.billing.dto.IssueInvoiceRequest;
import it.orbita.billing.dto.OrderBillingStatus;
import it.orbita.billing.dto.RecipientDto;
import it.orbita.billing.dto.SdiOutcomeRequest;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.BillingIssue;
import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.entity.Recipient;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.service.BillingDocumentService;
import it.orbita.billing.util.CourtesyPdf;
import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class BillingDocumentServiceImpl implements BillingDocumentService {

    private static final int MAX_PAGE = 100;
    private static final LocalDate FIRST_DAY = LocalDate.of(2000, 1, 1);
    private static final LocalDate LAST_DAY = LocalDate.of(2999, 12, 31);

    private final BillingDocumentRepository documents;
    private final ReceiptEntryRepository receipts;
    private final BillingIssueRepository issues;
    private final BillingSettingsRepository settings;
    private final SaleLedgerServiceImpl ledger;
    private final DocumentIssuerServiceImpl issuer;
    private final SdiExchangeServiceImpl exchange;
    private final ActivityLog activities;
    private final Clock clock;

    BillingDocumentServiceImpl(
            BillingDocumentRepository documents,
            ReceiptEntryRepository receipts,
            BillingIssueRepository issues,
            BillingSettingsRepository settings,
            SaleLedgerServiceImpl ledger,
            DocumentIssuerServiceImpl issuer,
            SdiExchangeServiceImpl exchange,
            ActivityLog activities,
            Clock clock) {
        this.documents = documents;
        this.receipts = receipts;
        this.issues = issues;
        this.settings = settings;
        this.ledger = ledger;
        this.issuer = issuer;
        this.exchange = exchange;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public DocumentPageResponse search(DocumentQuery query, int page, int size) {
        String text = Strings.trimToNull(query.text());
        Page<BillingDocument> found = documents.search(
                query.type(),
                query.status(),
                query.from() == null ? FIRST_DAY : query.from(),
                query.to() == null ? LAST_DAY : query.to(),
                text == null ? null : "%" + text.toLowerCase(Locale.ROOT) + "%",
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE)));
        return new DocumentPageResponse(
                found.stream().map(BillingDocumentServiceImpl::toSummary).toList(),
                found.getTotalElements(),
                found.getNumber(),
                found.getSize());
    }

    @Override
    public DocumentResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Override
    public OrderBillingStatus ofOrder(UUID orderId) {
        String key = DocumentIssuerServiceImpl.orderKey(orderId);
        DocumentSummaryResponse invoice = documents
                .findBySourceKey(key)
                .map(BillingDocumentServiceImpl::toSummary)
                .orElse(null);
        return new OrderBillingStatus(
                invoice,
                invoice == null && receipts.existsBySourceKey(key),
                issues.findFirstByOrderIdOrderByCreatedAtAsc(orderId)
                        .map(BillingIssue::getMessage)
                        .orElse(null));
    }

    @Override
    @Transactional
    public DocumentResponse issue(IssueInvoiceRequest request) {
        BillingDocument document = ledger.invoiceLater(request);
        activities.record(
                "INVOICE_ISSUED",
                "Fattura " + document.getNumber() + " emessa per l'ordine " + document.getOrderNumber());
        return toResponse(document);
    }

    @Override
    @Transactional
    public DocumentResponse correct(UUID id, RecipientDto recipient) {
        BillingSettings current = settings.lock()
                .orElseThrow(() -> new BusinessRuleException(
                        BillingErrorCode.NOT_CONFIGURED, "Mancano i dati fiscali dell'azienda"));
        BillingDocument document = lock(id);
        document.correctRecipient(DocumentIssuerServiceImpl.recipient(recipient));
        document.updateSeller(current.getSeller());
        issuer.prepareFile(document, current);
        activities.record("INVOICE_CORRECTED", "Cliente del documento " + document.getNumber() + " corretto");
        return toResponse(document);
    }

    @Override
    @Transactional
    public DocumentResponse send(UUID id) {
        BillingDocument document = exchange.transmit(id);
        activities.record("INVOICE_SENT", "Documento " + document.getNumber() + " inviato allo SDI");
        return toResponse(document);
    }

    @Override
    @Transactional
    public DocumentResponse recordOutcome(UUID id, SdiOutcomeRequest request) {
        BillingDocument document = lock(id);
        String message = Strings.trimToNull(request.message());
        document.close(request.status(), message, clock.instant());
        if (request.status() == SdiStatus.REJECTED) {
            exchange.announceRejection(document);
        }
        activities.record(
                "INVOICE_OUTCOME",
                "Esito SDI del documento " + document.getNumber() + " scritto a mano: " + request.status());
        return toResponse(document);
    }

    @Override
    public BillingFile xml(UUID id) {
        BillingDocument document = find(id);
        return new BillingFile(
                document.getFileName(), "application/xml", document.getXml().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public BillingFile pdf(UUID id) {
        return pdf(find(id));
    }

    static BillingFile pdf(BillingDocument document) {
        String name = (document.getType().label() + " " + document.getNumber()).replaceAll("[^A-Za-z0-9]+", "-");
        return new BillingFile(name + ".pdf", "application/pdf", CourtesyPdf.write(document));
    }

    private BillingDocument find(UUID id) {
        return documents.findById(id).orElseThrow(() -> new ResourceNotFoundException("Documento", id));
    }

    private BillingDocument lock(UUID id) {
        return documents.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Documento", id));
    }

    static DocumentSummaryResponse toSummary(BillingDocument document) {
        return new DocumentSummaryResponse(
                document.getId(),
                document.getType(),
                document.getNumber(),
                document.getIssueDate(),
                document.getOrderId(),
                document.getOrderNumber(),
                document.getSubject(),
                document.getRecipient().getName(),
                document.getTotal(),
                document.getSdiStatus(),
                document.getSdiMessage());
    }

    private static DocumentResponse toResponse(BillingDocument document) {
        Recipient recipient = document.getRecipient();
        return new DocumentResponse(
                document.getId(),
                document.getType(),
                document.getNumber(),
                document.getIssueDate(),
                document.getOrderId(),
                document.getOrderNumber(),
                document.getSubject(),
                document.getDueOn(),
                document.getRelated() == null ? null : document.getRelated().getNumber(),
                new RecipientDto(
                        recipient.getName(),
                        recipient.getTaxCode(),
                        recipient.getVatId(),
                        recipient.getSdiCode(),
                        recipient.getPec(),
                        new AddressDto(
                                recipient.getLine(),
                                recipient.getPostalCode(),
                                recipient.getCity(),
                                recipient.getProvince(),
                                recipient.getCountry())),
                document.getReason(),
                document.getLines().stream()
                        .map(line -> new DocumentLineResponse(
                                line.getCode(),
                                line.getDescription(),
                                line.getQuantity(),
                                line.getUnit(),
                                line.getUnitPrice(),
                                line.getTotal(),
                                line.getRate()))
                        .toList(),
                document.getVatSummary().stream()
                        .map(BillingExportServiceImpl::toResponse)
                        .toList(),
                document.getTaxable(),
                document.getVat(),
                document.getTotal(),
                document.getStampDuty(),
                document.getSdiStatus(),
                document.getSdiProvider(),
                document.getSdiMessage(),
                document.getSentAt(),
                document.getOutcomeAt(),
                document.getFileName(),
                document.getSdiStatus().isCorrectable());
    }
}
