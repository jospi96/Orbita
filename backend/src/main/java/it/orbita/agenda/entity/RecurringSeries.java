package it.orbita.agenda.entity;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Serie di appuntamenti ricorrenti (solo clienti registrati o staff). */
@Entity
@Table(name = "recurring_series")
public class RecurringSeries extends TenantScopedEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "operator_id", nullable = false)
    private UUID operatorId;

    @Column(name = "interval_weeks", nullable = false)
    private int intervalWeeks;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_date")
    private LocalDate endDate;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "recurring_series_service", joinColumns = @JoinColumn(name = "series_id"))
    @Column(name = "service_id")
    private Set<UUID> serviceIds = new HashSet<>();

    protected RecurringSeries() {}

    public RecurringSeries(
            UUID customerId,
            UUID locationId,
            UUID operatorId,
            int intervalWeeks,
            LocalDate startDate,
            LocalTime startTime,
            LocalDate endDate,
            Set<UUID> serviceIds) {
        if (intervalWeeks <= 0) {
            throw new DomainValidationException("L'intervallo in settimane deve essere positivo");
        }
        this.customerId = customerId;
        this.locationId = locationId;
        this.operatorId = operatorId;
        this.intervalWeeks = intervalWeeks;
        this.startDate = startDate;
        this.startTime = startTime;
        this.endDate = endDate;
        this.serviceIds = new HashSet<>(serviceIds);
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

    public int getIntervalWeeks() {
        return intervalWeeks;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public Set<UUID> getServiceIds() {
        return Set.copyOf(serviceIds);
    }
}
