package it.orbita.workforce.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Regole del contratto nazionale che servono al costo e alle assenze. Le ore sono a tempo pieno. */
@Embeddable
public class Terms {

    /** Mensilita' pagate in un anno: 13 o 14. */
    @Column(name = "months_per_year", nullable = false)
    private int monthsPerYear;

    /** Ore convenzionali del mese, per ricavare la paga oraria. */
    @Column(name = "hourly_divisor", nullable = false, precision = 6, scale = 2)
    private BigDecimal hourlyDivisor;

    @Column(name = "weekly_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal weeklyHours;

    @Column(name = "leave_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal leaveHours;

    @Column(name = "permit_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal permitHours;

    protected Terms() {}

    public Terms(
            int monthsPerYear,
            BigDecimal hourlyDivisor,
            BigDecimal weeklyHours,
            BigDecimal leaveHours,
            BigDecimal permitHours) {
        this.monthsPerYear = monthsPerYear;
        this.hourlyDivisor = hourlyDivisor;
        this.weeklyHours = weeklyHours;
        this.leaveHours = leaveHours;
        this.permitHours = permitHours;
    }

    public int getMonthsPerYear() {
        return monthsPerYear;
    }

    public BigDecimal getHourlyDivisor() {
        return hourlyDivisor;
    }

    public BigDecimal getWeeklyHours() {
        return weeklyHours;
    }

    public BigDecimal getLeaveHours() {
        return leaveHours;
    }

    public BigDecimal getPermitHours() {
        return permitHours;
    }
}
