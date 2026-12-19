package it.crm.agenda.booking;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.crm.shared.tenancy.TenantScopedEntity;

/**
 * Lista d'attesa generale per giorno e fascia oraria: quando si libera un posto si avvisa
 * il primo in attesa (ordine = created_at).
 */
@Entity
@Table(name = "waiting_list_entry")
public class WaitingListEntry extends TenantScopedEntity {

    public enum Status { WAITING, NOTIFIED, BOOKED, EXPIRED }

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
    private Status status = Status.WAITING;

    protected WaitingListEntry() {
    }

    public WaitingListEntry(UUID customerId, UUID locationId, LocalDate wantedDate, LocalTime fromTime,
            LocalTime toTime) {
        this.customerId = customerId;
        this.locationId = locationId;
        this.wantedDate = wantedDate;
        this.fromTime = fromTime;
        this.toTime = toTime;
    }

    public boolean covers(LocalTime time) {
        return (fromTime == null || !time.isBefore(fromTime)) && (toTime == null || time.isBefore(toTime));
    }

    void markNotified() {
        status = Status.NOTIFIED;
    }

    public UUID getCustomerId() { return customerId; }
    public UUID getLocationId() { return locationId; }
    public LocalDate getWantedDate() { return wantedDate; }
    public LocalTime getFromTime() { return fromTime; }
    public LocalTime getToTime() { return toTime; }
    public Status getStatus() { return status; }
}
