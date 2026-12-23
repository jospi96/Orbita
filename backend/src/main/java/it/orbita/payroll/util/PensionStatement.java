package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.dto.SlipPension;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.model.PensionPeriod;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableBuilder;

/** Distinta di un fondo pensione per un periodo: una riga per iscritto, dai cedolini dei mesi chiusi. */
public final class PensionStatement {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final int QUARTER = 3;

    private final PensionPeriod period;
    private final LocalDate from;
    private final List<Member> members;

    /** @param slips cedolini del periodo */
    public PensionStatement(UUID fundId, PensionPeriod period, LocalDate from, List<SlipResponse> slips) {
        this.period = period;
        this.from = from;
        Map<UUID, Member> found = new LinkedHashMap<>();
        for (SlipResponse slip : slips) {
            SlipPension pension = slip.pension();
            if (pension != null && pension.fundId().equals(fundId)) {
                found.merge(slip.employeeId(), Member.of(slip, pension), Member::plus);
            }
        }
        this.members = List.copyOf(found.values());
    }

    private record Member(
            String name,
            @Nullable String taxCode,
            boolean automatic,
            LocalDate since,
            @Nullable LocalDate endsOn,
            BigDecimal base,
            BigDecimal employee,
            BigDecimal company,
            BigDecimal severance) {

        static Member of(SlipResponse slip, SlipPension pension) {
            return new Member(
                    slip.employeeName(),
                    slip.taxCode(),
                    pension.automatic(),
                    pension.since(),
                    slip.details() == null ? null : slip.details().endsOn(),
                    pension.base(),
                    pension.employee(),
                    pension.company(),
                    pension.severance());
        }

        /** I dati della persona sono quelli dell'ultimo mese. */
        Member plus(Member later) {
            return new Member(
                    later.name,
                    later.taxCode,
                    later.automatic,
                    later.since,
                    later.endsOn,
                    base.add(later.base),
                    employee.add(later.employee),
                    company.add(later.company),
                    severance.add(later.severance));
        }

        BigDecimal total() {
            return employee.add(company).add(severance);
        }
    }

    /** Primo giorno del periodo che contiene un giorno. */
    public static LocalDate start(PensionPeriod period, LocalDate day) {
        int month =
                period == PensionPeriod.MONTH ? day.getMonthValue() : (day.getMonthValue() - 1) / QUARTER * QUARTER + 1;
        return LocalDate.of(day.getYear(), month, 1);
    }

    /** Mesi del periodo che comincia in un giorno. */
    public static List<YearMonth> months(PensionPeriod period, LocalDate from) {
        YearMonth first = YearMonth.from(from);
        return period == PensionPeriod.MONTH
                ? List.of(first)
                : List.of(first, first.plusMonths(1), first.plusMonths(2));
    }

    public static LocalDate dueOn(PensionPeriod period, LocalDate from, int day) {
        return months(period, from).getLast().plusMonths(1).atDay(day);
    }

    public String label() {
        return period == PensionPeriod.MONTH ? MONTH.format(from) : number() + "° trimestre " + from.getYear();
    }

    /** Causale del bonifico, dal modello del fondo. */
    public @Nullable String reference(@Nullable String pattern, @Nullable String company, @Nullable String taxCode) {
        return pattern == null
                ? null
                : pattern.replace("{cf}", taxCode == null ? "" : taxCode)
                        .replace("{azienda}", company == null ? "" : company)
                        .replace("{anno}", String.valueOf(from.getYear()))
                        .replace("{periodo}", String.valueOf(number()));
    }

    private int number() {
        return period == PensionPeriod.MONTH ? from.getMonthValue() : (from.getMonthValue() - 1) / QUARTER + 1;
    }

    public int size() {
        return members.size();
    }

    public BigDecimal employee() {
        return sum(Member::employee);
    }

    public BigDecimal company() {
        return sum(Member::company);
    }

    public BigDecimal severance() {
        return sum(Member::severance);
    }

    public BigDecimal total() {
        return sum(Member::total);
    }

    private BigDecimal sum(Function<Member, BigDecimal> amount) {
        return members.stream().map(amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Iscritti senza codice fiscale: il fondo non puo' riconoscerli. */
    public List<String> withoutTaxCode() {
        return members.stream()
                .filter(member -> member.taxCode() == null || member.taxCode().isBlank())
                .map(Member::name)
                .toList();
    }

    /** Distinta da scaricare; le note stanno sotto la tabella. */
    public DataTable table(String fundName, List<String> notes) {
        TableBuilder table = new TableBuilder("Distinta " + fundName, label())
                .text("Persona")
                .text("Codice fiscale")
                .text("Adesione")
                .date("Versamenti dal")
                .date("Fine del rapporto")
                .money("Retribuzione di calcolo")
                .money("Contributo dipendente")
                .money("Contributo azienda")
                .money("TFR")
                .money("Totale");
        LocalDate end = months(period, from).getLast().atEndOfMonth();
        for (Member member : members) {
            table.row(
                    member.name(),
                    member.taxCode(),
                    member.automatic() ? "Automatica" : "Esplicita",
                    member.since(),
                    member.endsOn() == null || member.endsOn().isAfter(end) ? null : member.endsOn(),
                    member.base(),
                    member.employee(),
                    member.company(),
                    member.severance(),
                    member.total());
        }
        table.totals("Totale", null, null, null, null, sum(Member::base), employee(), company(), severance(), total());
        notes.forEach(table::note);
        return table.build();
    }
}
