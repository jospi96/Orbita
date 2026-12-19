package it.crm.agenda.booking;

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
import jakarta.persistence.Version;

import it.crm.shared.tenancy.TenantScopedEntity;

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

    @Column(name = "series_id")
    private UUID seriesId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "appointment_line", joinColumns = @JoinColumn(name = "appointment_id"))
    @OrderColumn(name = "position")
    private List<AppointmentLine> lines = new ArrayList<>();

    @Version
    private long version;

    protected Appointment() {
    }

    Appointment(UUID customerId, UUID locationId, UUID operatorId, Instant startsAt, List<AppointmentLine> lines,
            BookingChannel channel, Instant rejectableUntil, boolean forced) {
        this.customerId = customerId;
        this.locationId = locationId;
        this.operatorId = operatorId;
        this.startsAt = startsAt;
        this.lines = new ArrayList<>(lines);
        this.endsAt = startsAt.plus(Duration.ofMinutes(lines.stream().mapToInt(AppointmentLine::getDurationMinutes).sum()));
        this.channel = channel;
        this.rejectableUntil = rejectableUntil;
        this.forced = forced;
    }

    public boolean isRejectable(Instant now) {
        return status == AppointmentStatus.CONFIRMED && rejectableUntil != null && now.isBefore(rejectableUntil);
    }

    void reject(String reason, Instant now) {
        if (!isRejectable(now)) {
            throw new IllegalStateException("La finestra di rifiuto e' scaduta o l'appuntamento non e' rifiutabile");
        }
        status = AppointmentStatus.REJECTED;
        rejectionReason = reason;
    }

    void reconfirm() {
        requireActive();
        status = AppointmentStatus.RECONFIRMED;
    }

    void cancel() {
        requireActive();
        status = AppointmentStatus.CANCELLED;
    }

    void markNoShow() {
        requireActive();
        status = AppointmentStatus.NO_SHOW;
    }

    void complete() {
        requireActive();
        status = AppointmentStatus.COMPLETED;
    }

    void assignToSeries(UUID seriesId) {
        this.seriesId = seriesId;
    }

    private void requireActive() {
        if (status != AppointmentStatus.CONFIRMED && status != AppointmentStatus.RECONFIRMED) {
            throw new IllegalStateException("Operazione non consentita nello stato " + status);
        }
    }

    public UUID getCustomerId() { return customerId; }
    public UUID getLocationId() { return locationId; }
    public UUID getOperatorId() { return operatorId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public AppointmentStatus getStatus() { return status; }
    public BookingChannel getChannel() { return channel; }
    public Instant getRejectableUntil() { return rejectableUntil; }
    public String getRejectionReason() { return rejectionReason; }
    public boolean isForced() { return forced; }
    public UUID getSeriesId() { return seriesId; }
    public List<AppointmentLine> getLines() { return List.copyOf(lines); }
}
