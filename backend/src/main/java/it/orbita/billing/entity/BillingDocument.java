package it.orbita.billing.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.DocumentType;
import it.orbita.billing.model.SdiStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;

/**
 * Fattura o nota di credito, in euro, di un ordine del negozio o di prestazioni con una causale. Azienda, cliente, righe e file XML sono copiati
 * all'emissione. Finche' lo SDI non l'ha accettata si possono correggere solo i dati del cliente.
 */
@Entity
@Table(name = "billing_document")
public class BillingDocument extends TenantScopedEntity {

    private static final int MAX_MESSAGE = 1000;

    /** Vendita o rimborso di origine: impedisce di emettere due volte lo stesso documento. */
    @Column(name = "source_key", nullable = false, updatable = false, length = 60)
    private String sourceKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, updatable = false, length = 20)
    private DocumentType type;

    @Column(name = "series_id", nullable = false, updatable = false)
    private UUID seriesId;

    @Column(nullable = false, updatable = false, length = 20)
    private String number;

    @Column(name = "document_year", nullable = false, updatable = false)
    private int year;

    @Column(name = "issue_date", nullable = false, updatable = false)
    private LocalDate issueDate;

    @Column(name = "order_id", updatable = false)
    private @Nullable UUID orderId;

    @Column(name = "order_number", updatable = false, length = 20)
    private @Nullable String orderNumber;

    /** Causale dei documenti che non nascono da un ordine. */
    @Column(updatable = false, length = 200)
    private @Nullable String subject;

    /** Scadenza del pagamento; nulla se la vendita e' gia' incassata. */
    @Column(name = "due_on", updatable = false)
    private @Nullable LocalDate dueOn;

    /** Conto su cui pagare. */
    @Column(updatable = false, length = 34)
    private @Nullable String iban;

    @Column(name = "refund_id", updatable = false)
    private @Nullable UUID refundId;

    /** Fattura a cui si riferisce la nota di credito. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_document_id", updatable = false)
    private @Nullable BillingDocument related;

    @Embedded
    private Seller seller;

    @Embedded
    private Recipient recipient;

    /** Modalita' di pagamento della fattura elettronica, es. MP08 carta. */
    @Column(name = "payment_code", nullable = false, updatable = false, length = 4)
    private String paymentCode;

    @Column(updatable = false, length = 200)
    private @Nullable String reason;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal taxable;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal vat;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal total;

    /** Imposta di bollo assolta dall'azienda, compresa in nessun totale; zero se non dovuta. */
    @Column(name = "stamp_duty", nullable = false, updatable = false, precision = 5, scale = 2)
    private BigDecimal stampDuty;

    @Enumerated(EnumType.STRING)
    @Column(name = "sdi_status", nullable = false, length = 20)
    private SdiStatus sdiStatus = SdiStatus.READY;

    @Column(name = "sdi_provider", length = 100)
    private @Nullable String sdiProvider;

    @Column(name = "sdi_reference", length = 200)
    private @Nullable String sdiReference;

    @Column(name = "sdi_message", length = MAX_MESSAGE)
    private @Nullable String sdiMessage;

    @Column(name = "sdi_attempts", nullable = false)
    private int sdiAttempts;

    /** Quando riprovare l'invio o chiedere di nuovo l'esito; nullo = non farlo da soli. */
    @Column(name = "sdi_next_at")
    private @Nullable Instant sdiNextAt;

    @Column(name = "sent_at")
    private @Nullable Instant sentAt;

    @Column(name = "outcome_at")
    private @Nullable Instant outcomeAt;

    @Column(name = "file_name", nullable = false, length = 60)
    private String fileName;

    /** Codice fiscale di chi trasmette il file: cambia con l'intermediario. */
    @Column(name = "transmitter_id", nullable = false, length = 28)
    private String transmitterId;

    @Column(nullable = false, columnDefinition = "text")
    private String xml;

    @ElementCollection
    @CollectionTable(name = "billing_document_line", joinColumns = @JoinColumn(name = "document_id"))
    @OrderColumn(name = "position")
    private List<DocumentLine> lines = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "billing_document_vat", joinColumns = @JoinColumn(name = "document_id"))
    @OrderColumn(name = "position")
    private List<VatSummary> vatSummary = new ArrayList<>();

    protected BillingDocument() {}

    public BillingDocument(Header header, Origin origin, Seller seller, Recipient recipient, Content content) {
        this.type = header.type();
        this.seriesId = header.seriesId();
        this.number = header.number();
        this.issueDate = header.issueDate();
        this.year = header.issueDate().getYear();
        this.sourceKey = origin.sourceKey();
        this.orderId = origin.orderId();
        this.orderNumber = origin.orderNumber();
        this.subject = origin.subject();
        this.refundId = origin.refundId();
        this.related = origin.related();
        this.seller = seller;
        this.recipient = recipient;
        this.paymentCode = content.paymentCode();
        this.reason = content.reason();
        this.dueOn = content.dueOn();
        this.iban = content.iban();
        this.stampDuty = content.stampDuty();
        this.lines.addAll(content.lines());
        this.vatSummary.addAll(content.vat());
        this.taxable = sum(VatSummary::getTaxable);
        this.vat = sum(VatSummary::getVat);
        this.total = taxable.add(vat);
    }

    public record Header(DocumentType type, UUID seriesId, String number, LocalDate issueDate) {}

    /** Vendita, rimborso o prestazione da cui nasce il documento: ha un ordine oppure una causale. */
    public record Origin(
            String sourceKey,
            @Nullable UUID orderId,
            @Nullable String orderNumber,
            @Nullable String subject,
            @Nullable UUID refundId,
            @Nullable BillingDocument related) {}

    public record Content(
            List<DocumentLine> lines,
            List<VatSummary> vat,
            String paymentCode,
            @Nullable String reason,
            BigDecimal stampDuty,
            @Nullable LocalDate dueOn,
            @Nullable String iban) {}

    private BigDecimal sum(Function<VatSummary, BigDecimal> amount) {
        return vatSummary.stream().map(amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Aggancia il file da trasmettere; {@code sendAt} nullo = l'invio lo decide l'utente. */
    public void attachFile(String newFileName, String newTransmitterId, String newXml, @Nullable Instant sendAt) {
        requireCorrectable();
        this.transmitterId = newTransmitterId;
        this.fileName = newFileName;
        this.xml = newXml;
        this.sdiStatus = SdiStatus.READY;
        this.sdiMessage = null;
        this.sdiReference = null;
        this.sdiAttempts = 0;
        this.sdiNextAt = sendAt;
        this.sentAt = null;
        this.outcomeAt = null;
    }

    public void correctRecipient(Recipient corrected) {
        requireCorrectable();
        this.recipient = corrected;
    }

    /** Con un documento corretto cambiano anche i dati dell'azienda, se erano la causa dello scarto. */
    public void updateSeller(Seller current) {
        requireCorrectable();
        this.seller = current;
    }

    public void requireReady() {
        if (sdiStatus != SdiStatus.READY) {
            throw state(
                    sdiStatus == SdiStatus.REJECTED
                            ? "e' stato scartato: correggilo prima di inviarlo di nuovo"
                            : "e' gia' stato inviato");
        }
    }

    public void markSent(String provider, String reference, Instant now, Instant checkAt) {
        requireReady();
        this.sdiStatus = SdiStatus.SENT;
        this.sdiProvider = provider;
        this.sdiReference = reference;
        this.sdiMessage = null;
        this.sdiAttempts = 0;
        this.sentAt = now;
        this.sdiNextAt = checkAt;
    }

    /** Scambio con l'intermediario non riuscito per un motivo passeggero: si riprova piu' tardi. */
    public void exchangeFailed(String message, Instant retryAt) {
        this.sdiAttempts++;
        this.sdiMessage = limit(message);
        this.sdiNextAt = retryAt;
    }

    public void checkAgainAt(Instant next) {
        this.sdiAttempts++;
        this.sdiMessage = null;
        this.sdiNextAt = next;
    }

    /** Smette di chiedere l'esito da solo: lo scrive l'utente. */
    public void stopChecking(@Nullable String message) {
        this.sdiNextAt = null;
        this.sdiMessage = message;
    }

    /** Esito dello SDI, letto dall'intermediario o scritto a mano. */
    public void close(SdiStatus outcome, @Nullable String message, Instant now) {
        if (sdiStatus == SdiStatus.DELIVERED || outcome == SdiStatus.READY || outcome == SdiStatus.SENT) {
            throw state("non puo' passare a questo stato");
        }
        this.sdiStatus = outcome;
        this.sdiMessage = message == null ? null : limit(message);
        this.outcomeAt = now;
        this.sdiNextAt = null;
        if (sentAt == null && outcome != SdiStatus.REJECTED) {
            this.sentAt = now;
        }
    }

    private void requireCorrectable() {
        if (!sdiStatus.isCorrectable()) {
            throw state("e' gia' allo SDI e non si puo' piu' correggere");
        }
    }

    private InvalidStateException state(String problem) {
        return new InvalidStateException(BillingErrorCode.DOCUMENT_STATE, "Il documento " + number + " " + problem);
    }

    private static String limit(String message) {
        return message.length() > MAX_MESSAGE ? message.substring(0, MAX_MESSAGE) : message;
    }

    public DocumentType getType() {
        return type;
    }

    public String getNumber() {
        return number;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public @Nullable UUID getOrderId() {
        return orderId;
    }

    public @Nullable String getOrderNumber() {
        return orderNumber;
    }

    public @Nullable String getSubject() {
        return subject;
    }

    /** Cosa si fattura, in poche parole: l'ordine o la causale. */
    public String describe() {
        return subject == null ? "Ordine " + orderNumber : subject;
    }

    public @Nullable LocalDate getDueOn() {
        return dueOn;
    }

    public @Nullable String getIban() {
        return iban;
    }

    public @Nullable UUID getRefundId() {
        return refundId;
    }

    public @Nullable BillingDocument getRelated() {
        return related;
    }

    public Seller getSeller() {
        return seller;
    }

    public Recipient getRecipient() {
        return recipient;
    }

    public String getPaymentCode() {
        return paymentCode;
    }

    public @Nullable String getReason() {
        return reason;
    }

    public BigDecimal getTaxable() {
        return taxable;
    }

    public BigDecimal getVat() {
        return vat;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getStampDuty() {
        return stampDuty;
    }

    public SdiStatus getSdiStatus() {
        return sdiStatus;
    }

    public @Nullable String getSdiProvider() {
        return sdiProvider;
    }

    public @Nullable String getSdiReference() {
        return sdiReference;
    }

    public @Nullable String getSdiMessage() {
        return sdiMessage;
    }

    public int getSdiAttempts() {
        return sdiAttempts;
    }

    public @Nullable Instant getSentAt() {
        return sentAt;
    }

    public @Nullable Instant getOutcomeAt() {
        return outcomeAt;
    }

    public String getTransmitterId() {
        return transmitterId;
    }

    public String getFileName() {
        return fileName;
    }

    public String getXml() {
        return xml;
    }

    public List<DocumentLine> getLines() {
        return List.copyOf(lines);
    }

    public List<VatSummary> getVatSummary() {
        return List.copyOf(vatSummary);
    }
}
