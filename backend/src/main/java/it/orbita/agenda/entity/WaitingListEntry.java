package it.orbita.agenda.entity;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.agenda.model.WaitingListStatus;
import it.orbita.shared.entity.TenantScopedEntity;

/**
 * Lista d'attesa per giorno e fascia oraria: quando si libera un posto si avvisa il primo in attesa
 * (ordine di inserimento).
 */
@Entity
@Table(name = "waiting_list_entry")
public class WaitingListEntry extends TenantScopedEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "wanted_date", nullable = false)
    private LocalDate wantedDate;

    @Column(name = "from_time")
    private LocalTime fromTime;

    @Column(name = "to_time")
    private LocalTime toTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WaitingListStatus status = WaitingListStatus.WAITING;

    protected WaitingListEntry() {}

    public WaitingListEntry(
            UUID customerId, UUID locationId, LocalDate wantedDate, LocalTime fromTime, LocalTime toTime) {
        this.customerId = customerId;
        this.locationId = locationId;
        this.wantedDate = wantedDate;
        this.fromTime = fromTime;
        this.toTime = toTime;
    }

    /** True se l'orario cade nella fascia richiesta (estremi nulli = nessun limite). */
    public boolean covers(LocalTime time) {
        return (fromTime == null || !time.isBefore(fromTime)) && (toTime == null || time.isBefore(toTime));
    }

    public void markNotified() {
        status = WaitingListStatus.NOTIFIED;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getLocationId() {
        return locationId;
    }

    public LocalDate getWantedDate() {
        return wantedDate;
    }

    public LocalTime getFromTime() {
        return fromTime;
    }

    public LocalTime getToTime() {
        return toTime;
    }

    public WaitingListStatus getStatus() {
        return status;
    }
}
