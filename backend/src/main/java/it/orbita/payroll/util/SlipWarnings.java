package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.entity.TaxRules;
import it.orbita.payroll.model.TaxRule;
import it.orbita.shared.util.PdfSheet;
import it.orbita.workforce.dto.Attendance;
import it.orbita.workforce.dto.AttendanceDay;
import it.orbita.workforce.dto.PayTerms;
import it.orbita.workforce.dto.SeniorityStatus;
import it.orbita.workforce.model.AttendanceOrigin;
import it.orbita.workforce.model.LeaveType;

/** Cosa controllare a mano in un cedolino. */
public final class SlipWarnings {

    /** Sopra questa cifra i bonus da restituire si dividono in dieci rate. */
    private static final BigDecimal RECOVERY_LIMIT = new BigDecimal(60);

    private static final BigDecimal FULL_TIME = new BigDecimal(100);

    private final List<String> found = new ArrayList<>();

    /** Regole vecchie rispetto all'anno del cedolino. */
    public SlipWarnings rules(TaxRules rules, int year) {
        int from = rules.getValidFrom().getYear();
        return add(
                from < year,
                "Le regole usate sono quelle del " + from + ": controlla se per il " + year + " sono cambiate");
    }

    public SlipWarnings attendance(Attendance attendance) {
        BigDecimal missing = attendance.total(AttendanceDay::missing);
        BigDecimal extra = attendance.total(AttendanceDay::extra);
        add(
                attendance.origin() == AttendanceOrigin.WAITING,
                "Le ore del mese non sono ancora approvate: vale il calendario");
        add(
                attendance.origin() == AttendanceOrigin.APPROVED && missing.signum() > 0,
                "Ore previste e non giustificate, pagate lo stesso: " + PdfSheet.number(missing));
        add(extra.signum() > 0, "Ore oltre l'orario da valutare come straordinario: " + PdfSheet.number(extra));
        return add(
                attendance.absent(LeaveType.SICKNESS).signum() > 0
                        || attendance.absent(LeaveType.MATERNITY).signum() > 0,
                "L'indennità dell'INPS è stimata sulle ore di assenza: confrontala con il conto dell'INPS");
    }

    /** Scatti maturati e non ancora scritti nel contratto della persona. */
    public SlipWarnings seniority(PayTerms terms, LocalDate day) {
        if (terms.seniority() == null) {
            return this;
        }
        SeniorityStatus status = terms.seniority().on(day, FULL_TIME);
        return add(
                status.due().compareTo(terms.seniorityPay()) > 0,
                "Scatti di anzianità maturati: " + status.steps() + ", " + PdfSheet.amount(status.due())
                        + " euro al mese a tempo pieno. Nel contratto della persona ce ne sono "
                        + PdfSheet.amount(terms.seniorityPay()) + ": aggiorna le condizioni");
    }

    public SlipWarnings totals(SlipTotals totals, Attendance attendance, TaxTables tables) {
        BigDecimal days = BigDecimal.valueOf(attendance.days().stream()
                .filter(day -> day.employed()
                        && day.expected().signum() > 0
                        && day.absences().keySet().stream()
                                .noneMatch(type -> type == LeaveType.SICKNESS
                                        || type == LeaveType.MATERNITY
                                        || type == LeaveType.UNPAID))
                .count());
        add(
                totals.contributionBase().compareTo(days.multiply(tables.amount(TaxRule.DAILY_MINIMUM))) < 0,
                "L'imponibile dei contributi è sotto il minimale: va verificato");
        return add(totals.net().signum() < 0, "Il netto è negativo");
    }

    /** Controlli del conguaglio. */
    public SlipWarnings settled(YearPosition before, SlipCalculator.Slip slip, TaxTables tables) {
        add(
                before.contributionBase()
                                .add(slip.position().contributionBase())
                                .compareTo(tables.amount(TaxRule.CONTRIBUTION_CEILING))
                        > 0,
                "La retribuzione dell'anno supera il massimale dei contributi: per chi è iscritto dal 1996 i contributi"
                        + " in più vanno tolti a mano");
        BigDecimal pension = before.pension().add(slip.position().pension());
        add(
                pension.compareTo(tables.amount(TaxRule.PENSION_LIMIT)) > 0,
                "I contributi al fondo pensione dell'anno superano il limite non tassato: la parte in più è nel reddito");
        BigDecimal back = slip.position()
                .exemptSum()
                .min(BigDecimal.ZERO)
                .add(slip.position().bonus().min(BigDecimal.ZERO))
                .negate();
        return add(
                back.compareTo(RECOVERY_LIMIT) > 0,
                "I bonus da restituire superano 60 euro: la legge permette di trattenerli in dieci rate");
    }

    public SlipWarnings add(boolean when, String text) {
        if (when) {
            found.add(text);
        }
        return this;
    }

    public List<String> list() {
        return List.copyOf(found);
    }
}
