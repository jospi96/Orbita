package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Ore di un giorno su una riga di commessa oppure su un'attivita' interna. */
@Entity
@Table(name = "consulting_time_entry")
public class TimeEntry extends TenantScopedEntity {

    @Column(name = "day_on", nullable = false, updatable = false)
    private LocalDate day;

    @Column(name = "project_line_id", updatable = false)
    private @Nullable UUID projectLineId;

    @Column(name = "activity_id", updatable = false)
    private @Nullable UUID activityId;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal hours;

    protected TimeEntry() {}

    TimeEntry(Slot slot, BigDecimal hours) {
        day = slot.day();
        projectLineId = slot.projectLineId();
        activityId = slot.activityId();
        this.hours = hours;
    }

    /** Dove cadono le ore: un giorno e un lavoro. In un mese ce n'e' uno solo uguale. */
    public record Slot(
            LocalDate day,
            @Nullable UUID projectLineId,
            @Nullable UUID activityId) {}

    void setHours(BigDecimal newHours) {
        hours = newHours;
    }

    public Slot slot() {
        return new Slot(day, projectLineId, activityId);
    }

    public LocalDate getDay() {
        return day;
    }

    public @Nullable UUID getProjectLineId() {
        return projectLineId;
    }

    public @Nullable UUID getActivityId() {
        return activityId;
    }

    public BigDecimal getHours() {
        return hours;
    }
}
