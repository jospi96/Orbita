package it.orbita.agenda.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.model.WorkSpan;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.InvalidStateException;

/** Appuntamento: uno o piu' servizi con un operatore, in una sede, a partire da {@code startsAt}. */
@Entity
@Table(name = "appointment")
public class Appointment extends TenantScopedEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "operator_id", nullable = false)
    private UUID operatorId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.CONFIRMED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingChannel channel;

    /** Fino a quando il salone puo' rifiutare (solo prenotazioni online). */
    @Column(name = "rejectable_until")
    private Instant rejectableUntil;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    /** Inserito dallo staff fuori dalle regole (RF-22). */
    @Column(nullable = false)
    private boolean forced;

    /** Vero se durante l'appuntamento c'e' una posa, in cui l'operatore puo' servire un altro cliente. */
    @Column(name = "has_pause", nullable = false)
    private boolean hasPause;

    @Column(name = "series_id")
    private UUID seriesId;

    /** Account con cui il cliente ha prenotato; nullo per l'ospite e per chi ha prenotato al banco. */
    @Column(name = "account_id")
    private UUID accountId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "appointment_line", joinColumns = @JoinColumn(name = "appointment_id"))
    @OrderColumn(name = "position")
    private List<AppointmentLine> lines = new ArrayList<>();

    protected Appointment() {}

    public Appointment(
            UUID customerId,
            UUID locationId,
            UUID operatorId,
            Instant startsAt,
            List<AppointmentLine> lines,
            BookingChannel channel,
            Instant rejectableUntil,
            boolean forced) {
        if (lines == null || lines.isEmpty()) {
            throw new DomainValidationException("Un appuntamento deve contenere almeno un servizio");
        }
        this.customerId = customerId;
        this.locationId = locationId;
        this.operatorId = operatorId;
        this.startsAt = startsAt;
        this.lines = new ArrayList<>(lines);
        this.endsAt = startsAt.plus(Duration.ofMinutes(totalDurationMinutes()));
        this.channel = channel;
        this.rejectableUntil = rejectableUntil;
        this.forced = forced;
        this.hasPause = lines.stream().anyMatch(AppointmentLine::hasPause);
    }

    /** Minuti dall'inizio in cui l'operatore e' occupato. */
    public List<WorkSpan> workSpans() {
        return AppointmentLine.workSpans(lines);
    }

    public int totalDurationMinutes() {
        return lines.stream().mapToInt(AppointmentLine::getDurationMinutes).sum();
    }

    public boolean isRejectable(Instant now) {
        return status == AppointmentStatus.CONFIRMED && rejectableUntil != null && now.isBefore(rejectableUntil);
    }

    public void reject(String reason, Instant now) {
        if (!isRejectable(now)) {
            throw new InvalidStateException(
                    AgendaErrorCode.REJECTION_WINDOW_EXPIRED,
                    "La finestra di rifiuto e' scaduta o l'appuntamento non e' rifiutabile");
        }
        status = AppointmentStatus.REJECTED;
        rejectionReason = reason;
    }

    /** Sposta l'appuntamento: stessa durata, nuovo orario e/o operatore. */
    public void reschedule(UUID newOperatorId, Instant newStartsAt, boolean outsideRules) {
        requireActive();
        operatorId = newOperatorId;
        startsAt = newStartsAt;
        endsAt = newStartsAt.plus(Duration.ofMinutes(totalDurationMinutes()));
        forced = forced || outsideRules;
    }

    public void reconfirm() {
        requireActive();
        status = AppointmentStatus.RECONFIRMED;
    }

    public void cancel() {
        requireActive();
        status = AppointmentStatus.CANCELLED;
    }

    public void markNoShow(Instant now) {
        requireActive();
        if (startsAt.isAfter(now)) {
            throw new InvalidStateException(
                    AgendaErrorCode.INVALID_APPOINTMENT_STATE,
                    "L'appuntamento non e' ancora iniziato: non si puo' segnare l'assenza");
        }
        status = AppointmentStatus.NO_SHOW;
    }

    public void complete() {
        requireActive();
        status = AppointmentStatus.COMPLETED;
    }

    public void assignToSeries(UUID newSeriesId) {
        this.seriesId = newSeriesId;
    }

    private void requireActive() {
        if (!status.isActive()) {
            throw new InvalidStateException(
                    AgendaErrorCode.INVALID_APPOINTMENT_STATE, "Operazione non consentita nello stato " + status);
        }
    }

    public void bookedWith(UUID account) {
        this.accountId = account;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getLocationId() {
        return locationId;
    }

    public UUID getOperatorId() {
        return operatorId;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public BookingChannel getChannel() {
        return channel;
    }

    public Instant getRejectableUntil() {
        return rejectableUntil;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public boolean isForced() {
        return forced;
    }

    public UUID getSeriesId() {
        return seriesId;
    }

    public List<AppointmentLine> getLines() {
        return List.copyOf(lines);
    }
}
