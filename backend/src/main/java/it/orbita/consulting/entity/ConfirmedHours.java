package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Ore di un giorno copiate nella richiesta al cliente. */
@Embeddable
public class ConfirmedHours {

    @Column(name = "day_on", nullable = false)
    private LocalDate day;

    @Column(name = "project_line_id", nullable = false)
    private UUID projectLineId;

    @Column(name = "employee_name", length = 201)
    private @Nullable String employeeName;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal hours;

    protected ConfirmedHours() {}

    public ConfirmedHours(
            LocalDate day, UUID projectLineId, @Nullable String employeeName, String description, BigDecimal hours) {
        this.day = day;
        this.projectLineId = projectLineId;
        this.employeeName = employeeName;
        this.description = description;
        this.hours = hours;
    }

    /** Vero se le ore sono le stesse; nomi e descrizioni possono cambiare. */
    boolean sameAs(ConfirmedHours other) {
        return day.equals(other.day) && projectLineId.equals(other.projectLineId) && hours.compareTo(other.hours) == 0;
    }

    public LocalDate getDay() {
        return day;
    }

    public UUID getProjectLineId() {
        return projectLineId;
    }

    public @Nullable String getEmployeeName() {
        return employeeName;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getHours() {
        return hours;
    }
}
