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
import it.orbita.consulting.model.ConfirmationStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/** Ore di una commessa in un mese mandate al cliente perche' le confermi. */
@Entity
@Table(name = "consulting_confirmation")
public class HoursConfirmation extends TenantScopedEntity {

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    /** Segreto del link; cambia a ogni richiesta, cosi' quello vecchio non vale piu'. */
    @Column(nullable = false, length = 64)
    private String token;

    @Column(name = "contact_name", nullable = false, length = 150)
    private String contactName;

    @Column(name = "contact_email", nullable = false, length = 254)
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConfirmationStatus status = ConfirmationStatus.SENT;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(name = "answered_at")
    private @Nullable Instant answeredAt;

    @Column(name = "answered_by", length = 150)
    private @Nullable String answeredBy;

    /** Cosa non torna al cliente. */
    @Column(length = 1000)
    private @Nullable String note;

    @ElementCollection
    @CollectionTable(name = "consulting_confirmation_row", joinColumns = @JoinColumn(name = "confirmation_id"))
    @OrderColumn(name = "position")
    private List<ConfirmedHours> rows = new ArrayList<>();

    protected HoursConfirmation() {}

    public HoursConfirmation(UUID projectId, LocalDate month) {
        this.projectId = projectId;
        this.month = month;
    }

    /** Chiede la conferma di queste ore; una risposta precedente non vale piu'. */
    public void ask(String newToken, String name, String email, List<ConfirmedHours> hours, Instant now) {
        token = newToken;
        contactName = name;
        contactEmail = email;
        status = ConfirmationStatus.SENT;
        sentAt = now;
        answeredAt = null;
        answeredBy = null;
        note = null;
        rows.clear();
        rows.addAll(hours);
    }

    public void answer(boolean confirmed, String by, @Nullable String newNote, Instant now) {
        if (status != ConfirmationStatus.SENT) {
            throw new InvalidStateException(
                    ConsultingErrorCode.HOURS_ANSWERED, "A questa richiesta e' gia' stata data una risposta");
        }
        status = confirmed ? ConfirmationStatus.CONFIRMED : ConfirmationStatus.DISPUTED;
        answeredBy = by;
        answeredAt = now;
        note = confirmed ? null : Strings.trimToNull(newNote);
    }

    /** Vero se le ore approvate adesso sono ancora quelle mandate al cliente. */
    public boolean covers(List<ConfirmedHours> current) {
        return rows.size() == current.size()
                && rows.stream().allMatch(row -> current.stream().anyMatch(row::sameAs));
    }

    public BigDecimal total() {
        return rows.stream().map(ConfirmedHours::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public UUID getProjectId() {
        return projectId;
    }

    public LocalDate getMonth() {
        return month;
    }

    public String getToken() {
        return token;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public ConfirmationStatus getStatus() {
        return status;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public @Nullable String getAnsweredBy() {
        return answeredBy;
    }

    public @Nullable String getNote() {
        return note;
    }

    public List<ConfirmedHours> getRows() {
        return List.copyOf(rows);
    }
}
