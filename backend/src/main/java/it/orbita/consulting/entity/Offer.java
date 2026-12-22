package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.OfferStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/**
 * Offerta a un'azienda cliente, che la accetta o la rifiuta da un link segreto. Ogni modifica la riporta
 * in bozza e cambia {@code revision}: cosi' il cliente risponde sempre alla versione che ha davanti.
 */
@Entity
@Table(name = "consulting_offer")
public class Offer extends TenantScopedEntity {

    @Column(nullable = false, length = 20, updatable = false)
    private String number;

    /** Segreto del link del cliente. */
    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    /** Chi segue l'offerta: diventa il responsabile della commessa. */
    @Column(name = "manager_id")
    private @Nullable UUID managerId;

    @Column(name = "contact_name", nullable = false, length = 150)
    private String contactName;

    @Column(name = "contact_email", nullable = false, length = 254)
    private String contactEmail;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "starts_on")
    private @Nullable LocalDate startsOn;

    @Column(name = "ends_on")
    private @Nullable LocalDate endsOn;

    /** Ultimo giorno in cui il cliente puo' accettare. */
    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    /** Condizioni di pagamento del cliente, copiate quando si scrive l'offerta. */
    @Column(name = "payment_days", nullable = false)
    private int paymentDays;

    @Column(name = "end_of_month", nullable = false)
    private boolean endOfMonth;

    @Column(length = 2000)
    private @Nullable String message;

    @Column(length = 4000)
    private @Nullable String terms;

    @Column(name = "internal_note", length = 2000)
    private @Nullable String internalNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status = OfferStatus.DRAFT;

    @Column(nullable = false)
    private int revision;

    @Column(name = "sent_at")
    private @Nullable Instant sentAt;

    @Column(name = "answered_at")
    private @Nullable Instant answeredAt;

    @Column(name = "answered_by", length = 150)
    private @Nullable String answeredBy;

    @Column(name = "decline_reason", length = 1000)
    private @Nullable String declineReason;

    @ElementCollection
    @CollectionTable(name = "consulting_offer_line", joinColumns = @JoinColumn(name = "offer_id"))
    @OrderColumn(name = "position")
    private List<OfferLine> lines = new ArrayList<>();

    protected Offer() {}

    public Offer(String number, String token, Content content) {
        this.number = number;
        this.token = token;
        apply(content);
    }

    /** Tutto quello che l'azienda puo' cambiare. */
    public record Content(
            UUID clientId,
            @Nullable UUID managerId,
            String contactName,
            String contactEmail,
            String title,
            @Nullable LocalDate startsOn,
            @Nullable LocalDate endsOn,
            LocalDate validUntil,
            int paymentDays,
            boolean endOfMonth,
            @Nullable String message,
            @Nullable String terms,
            @Nullable String internalNote,
            List<OfferLine> lines) {}

    /** Modifica l'offerta, anche dopo un rifiuto: va rimandata perche' il cliente possa accettarla. */
    public void update(Content content) {
        requireOpen();
        apply(content);
        status = OfferStatus.DRAFT;
        answeredAt = null;
        answeredBy = null;
        declineReason = null;
    }

    private void apply(Content content) {
        if (content.startsOn() != null
                && content.endsOn() != null
                && content.endsOn().isBefore(content.startsOn())) {
            throw new DomainValidationException("La fine del periodo non puo' precedere l'inizio");
        }
        clientId = content.clientId();
        managerId = content.managerId();
        contactName = Strings.requireText(content.contactName(), "Referente");
        contactEmail = Strings.requireText(content.contactEmail(), "Email");
        title = Strings.requireText(content.title(), "Oggetto");
        startsOn = content.startsOn();
        endsOn = content.endsOn();
        validUntil = content.validUntil();
        paymentDays = content.paymentDays();
        endOfMonth = content.endOfMonth();
        message = Strings.trimToNull(content.message());
        terms = Strings.trimToNull(content.terms());
        internalNote = Strings.trimToNull(content.internalNote());
        lines.clear();
        lines.addAll(content.lines());
        revision++;
    }

    public void send(LocalDate today, Instant now) {
        if (status != OfferStatus.DRAFT && status != OfferStatus.SENT) {
            throw new InvalidStateException(
                    ConsultingErrorCode.OFFER_STATE, "L'offerta " + number + " ha gia' una risposta o e' annullata");
        }
        if (validUntil.isBefore(today)) {
            throw new BusinessRuleException(
                    ConsultingErrorCode.OFFER_EXPIRED, "La data di validita' e' passata: spostala prima di mandarla");
        }
        status = OfferStatus.SENT;
        sentAt = now;
    }

    public void accept(String by, Instant now) {
        answer(OfferStatus.ACCEPTED, by, now);
    }

    public void decline(String by, @Nullable String reason, Instant now) {
        answer(OfferStatus.DECLINED, by, now);
        declineReason = Strings.trimToNull(reason);
    }

    private void answer(OfferStatus outcome, String by, Instant now) {
        if (status != OfferStatus.DRAFT && status != OfferStatus.SENT) {
            throw new InvalidStateException(
                    ConsultingErrorCode.OFFER_STATE, "L'offerta " + number + " ha gia' una risposta o e' annullata");
        }
        status = outcome;
        answeredBy = Strings.requireText(by, "Nome");
        answeredAt = now;
    }

    public void cancel() {
        requireOpen();
        status = OfferStatus.CANCELLED;
    }

    private void requireOpen() {
        if (status == OfferStatus.ACCEPTED || status == OfferStatus.CANCELLED) {
            throw new InvalidStateException(
                    ConsultingErrorCode.OFFER_STATE, "L'offerta " + number + " e' chiusa e non si modifica piu'");
        }
    }

    public boolean isExpired(LocalDate today) {
        return status == OfferStatus.SENT && validUntil.isBefore(today);
    }

    /** Vero se il cliente la vede dal link: le bozze e quelle annullate no. */
    public boolean isPublished() {
        return status != OfferStatus.DRAFT && status != OfferStatus.CANCELLED;
    }

    public BigDecimal total() {
        return lines.stream().map(OfferLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getNumber() {
        return number;
    }

    public String getToken() {
        return token;
    }

    public @Nullable UUID getManagerId() {
        return managerId;
    }

    public UUID getClientId() {
        return clientId;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getTitle() {
        return title;
    }

    public @Nullable LocalDate getStartsOn() {
        return startsOn;
    }

    public @Nullable LocalDate getEndsOn() {
        return endsOn;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public int getPaymentDays() {
        return paymentDays;
    }

    public boolean isEndOfMonth() {
        return endOfMonth;
    }

    public @Nullable String getMessage() {
        return message;
    }

    public @Nullable String getTerms() {
        return terms;
    }

    public @Nullable String getInternalNote() {
        return internalNote;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public int getRevision() {
        return revision;
    }

    public @Nullable Instant getSentAt() {
        return sentAt;
    }

    public @Nullable Instant getAnsweredAt() {
        return answeredAt;
    }

    public @Nullable String getAnsweredBy() {
        return answeredBy;
    }

    public @Nullable String getDeclineReason() {
        return declineReason;
    }

    public List<OfferLine> getLines() {
        return List.copyOf(lines);
    }
}
