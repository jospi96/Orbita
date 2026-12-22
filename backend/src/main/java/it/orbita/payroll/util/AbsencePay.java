package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.entity.AgreementRules;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.AgreementRule;
import it.orbita.payroll.model.SlipSection;
import it.orbita.payroll.model.TaxRule;
import it.orbita.workforce.dto.AttendanceDay;
import it.orbita.workforce.model.LeaveType;

/**
 * Malattia e maternita': si toglie la paga delle ore di assenza e si aggiungono l'indennita' dell'INPS, senza
 * contributi, e la parte dell'azienda. La seconda completa la prima fino alla percentuale del contratto; siccome
 * sull'indennita' non si pagano contributi, si conta come se ci fossero, per non superare il netto normale.
 */
public final class AbsencePay {

    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final int PRECISION = 10;

    private final TaxRules law;
    private final AgreementRules agreement;
    private final BigDecimal hourly;
    private final List<SlipCalculator.Line> lines = new ArrayList<>();

    private AbsencePay(TaxRules law, AgreementRules agreement, BigDecimal hourly) {
        this.law = law;
        this.agreement = agreement;
        this.hourly = hourly;
    }

    public static List<SlipCalculator.Line> lines(
            TaxRules law, AgreementRules agreement, BigDecimal hourly, List<AttendanceDay> days) {
        AbsencePay pay = new AbsencePay(law, agreement, hourly);
        pay.unpaid(days);
        pay.replaced("Malattia", days, LeaveType.SICKNESS, pay::sickness);
        pay.replaced("Maternità", days, LeaveType.MATERNITY, day -> pay.maternity());
        return pay.lines;
    }

    /** Percentuali della paga normale: quanta ne da' l'INPS e quanta ne garantisce il contratto. */
    private record Cover(BigDecimal inps, BigDecimal granted) {}

    private void unpaid(List<AttendanceDay> days) {
        BigDecimal hours =
                days.stream().map(day -> hours(day, LeaveType.UNPAID)).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (hours.signum() > 0) {
            lines.add(SlipCalculator.Line.pay(
                    "Assenza non retribuita, ore",
                    hours,
                    hourly,
                    cents(hours.multiply(hourly)).negate()));
        }
    }

    private void replaced(String name, List<AttendanceDay> days, LeaveType type, Function<AttendanceDay, Cover> cover) {
        BigDecimal hours = BigDecimal.ZERO;
        BigDecimal inps = BigDecimal.ZERO;
        BigDecimal company = BigDecimal.ZERO;
        BigDecimal kept = HUNDRED.subtract(agreement.amount(AgreementRule.EMPLOYEE_PERCENT));
        for (AttendanceDay day : days) {
            BigDecimal absent = hours(day, type);
            if (absent.signum() == 0) {
                continue;
            }
            Cover share = cover.apply(day);
            BigDecimal normal = absent.multiply(hourly);
            BigDecimal paid = TaxTables.percent(normal, share.inps());
            BigDecimal asIfTaxed = paid.multiply(HUNDRED).divide(kept, PRECISION, RoundingMode.HALF_UP);
            hours = hours.add(absent);
            inps = inps.add(paid);
            company = company.add(TaxTables.percent(normal, share.granted())
                    .subtract(asIfTaxed)
                    .max(BigDecimal.ZERO));
        }
        if (hours.signum() == 0) {
            return;
        }
        // Il TFR matura sulla paga normale anche durante queste assenze.
        add(
                name + ", ore tolte dalla paga",
                hours,
                hourly,
                cents(hours.multiply(hourly)).negate(),
                true);
        add(name + ", indennità INPS", null, null, cents(inps), false);
        add(name + ", a carico dell'azienda", null, null, cents(company), true);
    }

    private void add(
            String label,
            @Nullable BigDecimal quantity,
            @Nullable BigDecimal rate,
            BigDecimal amount,
            boolean contributed) {
        if (amount.signum() != 0) {
            lines.add(new SlipCalculator.Line(
                    SlipSection.EARNINGS, label, quantity, rate, amount, contributed, true, false));
        }
    }

    private Cover sickness(AttendanceDay day) {
        int count = day.sicknessDay();
        boolean first = count <= days(TaxRule.SICK_WAITING_DAYS);
        boolean early = count <= days(TaxRule.SICK_EARLY_DAYS);
        BigDecimal inps = early ? law.amount(TaxRule.SICK_EARLY_PERCENT) : law.amount(TaxRule.SICK_LATE_PERCENT);
        boolean covered = agreement.amount(AgreementRule.SICK_INPS).signum() > 0
                && !first
                && count <= days(TaxRule.SICK_LAST_DAY);
        AgreementRule granted = first
                ? AgreementRule.SICK_FIRST_PERCENT
                : early ? AgreementRule.SICK_EARLY_PERCENT : AgreementRule.SICK_LATE_PERCENT;
        return new Cover(covered ? inps : BigDecimal.ZERO, agreement.amount(granted));
    }

    private Cover maternity() {
        return new Cover(
                law.amount(TaxRule.MATERNITY_PERCENT), agreement.amount(AgreementRule.MATERNITY_GRANTED_PERCENT));
    }

    private int days(TaxRule rule) {
        return law.amount(rule).intValue();
    }

    private static BigDecimal hours(AttendanceDay day, LeaveType type) {
        return day.absences().getOrDefault(type, BigDecimal.ZERO);
    }

    private static BigDecimal cents(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
