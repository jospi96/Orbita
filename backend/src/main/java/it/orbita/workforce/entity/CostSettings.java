package it.orbita.workforce.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Percentuali e ore con cui l'azienda stima il costo del lavoro. */
@Entity
@Table(name = "workforce_cost_settings")
public class CostSettings extends TenantScopedEntity {

    /** Contributi a carico dell'azienda, sulla retribuzione lorda: valore di partenza da correggere. */
    @Column(name = "contribution_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal contributionPercent = new BigDecimal("30.00");

    /** Il TFR e' la retribuzione annua divisa per questo numero. */
    @Column(name = "severance_divisor", nullable = false, precision = 5, scale = 2)
    private BigDecimal severanceDivisor = new BigDecimal("13.50");

    /** Ore di festivita' che cadono in giorni lavorativi in un anno, a tempo pieno. */
    @Column(name = "holiday_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal holidayHours = new BigDecimal("80.00");

    public void update(BigDecimal contributions, BigDecimal severance, BigDecimal holidays) {
        contributionPercent = contributions;
        severanceDivisor = severance;
        holidayHours = holidays;
    }

    public BigDecimal getContributionPercent() {
        return contributionPercent;
    }

    public BigDecimal getSeveranceDivisor() {
        return severanceDivisor;
    }

    public BigDecimal getHolidayHours() {
        return holidayHours;
    }
}
