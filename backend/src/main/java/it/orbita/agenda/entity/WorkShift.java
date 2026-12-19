package it.orbita.agenda.entity;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Turno settimanale ricorrente di un operatore in una sede. */
@Entity
@Table(name = "work_shift")
public class WorkShift extends TenantScopedEntity {

    @Column(name = "operator_id", nullable = false)
    private UUID operatorId;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 10)
    private DayOfWeek dayOfWeek;

    @Column(name = "starts_at", nullable = false)
    private LocalTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private LocalTime endsAt;

    protected WorkShift() {}

    public WorkShift(UUID operatorId, UUID locationId, DayOfWeek dayOfWeek, LocalTime startsAt, LocalTime endsAt) {
        if (!startsAt.isBefore(endsAt)) {
            throw new DomainValidationException("L'inizio del turno deve precedere la fine");
        }
        this.operatorId = operatorId;
        this.locationId = locationId;
        this.dayOfWeek = dayOfWeek;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    public UUID getOperatorId() {
        return operatorId;
    }

    public UUID getLocationId() {
        return locationId;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartsAt() {
        return startsAt;
    }

    public LocalTime getEndsAt() {
        return endsAt;
    }
}
