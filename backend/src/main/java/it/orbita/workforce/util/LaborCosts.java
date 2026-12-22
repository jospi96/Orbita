package it.orbita.workforce.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

import it.orbita.shared.exception.DomainValidationException;
import it.orbita.workforce.dto.CostSettingsDto;
import it.orbita.workforce.dto.LaborCost;

/** Calcolo del costo del lavoro: numeri in ingresso, nessun accesso ai dati. */
public final class LaborCosts {

    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final BigDecimal WEEKS = new BigDecimal(52);
    private static final BigDecimal HOURS_PER_DAY = new BigDecimal(8);

    private LaborCosts() {}

    /** Retribuzione mensile a tempo pieno e percentuale di part-time. */
    public record Pay(BigDecimal fullTimeMonthly, BigDecimal partTimePercent) {}

    /** Orario e assenze annue del contratto nazionale, a tempo pieno. */
    public record Year(int months, BigDecimal weeklyHours, BigDecimal leaveHours, BigDecimal permitHours) {}

    public static LaborCost ofEmployee(Pay pay, Year year, CostSettingsDto settings) {
        BigDecimal monthly = share(pay.fullTimeMonthly(), pay.partTimePercent());
        BigDecimal annual = monthly.multiply(BigDecimal.valueOf(year.months()));
        BigDecimal contributions = share(annual, settings.contributionPercent());
        BigDecimal severance = annual.divide(settings.severanceDivisor(), 2, RoundingMode.HALF_UP);
        BigDecimal cost = annual.add(contributions).add(severance);
        BigDecimal fullTimeHours = year.weeklyHours()
                .multiply(WEEKS)
                .subtract(year.leaveHours())
                .subtract(year.permitHours())
                .subtract(settings.holidayHours());
        BigDecimal hours = share(fullTimeHours, pay.partTimePercent());
        if (hours.signum() <= 0) {
            throw new DomainValidationException("Ferie, permessi e festivita' superano le ore dell'anno");
        }
        BigDecimal hourly = cost.divide(hours, 2, RoundingMode.HALF_UP);
        BigDecimal daily = cost.multiply(HOURS_PER_DAY).divide(hours, 2, RoundingMode.HALF_UP);
        return new LaborCost(monthly, annual, contributions, severance, cost, hours, hourly, daily);
    }

    public static LaborCost ofExternal(BigDecimal dailyRate) {
        BigDecimal hourly = dailyRate.divide(HOURS_PER_DAY, 2, RoundingMode.HALF_UP);
        return new LaborCost(null, null, null, null, null, null, hourly, dailyRate);
    }

    private static BigDecimal share(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}
