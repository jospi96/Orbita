package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import it.orbita.payroll.dto.PayrollMonthResponse;
import it.orbita.payroll.dto.SlipLineResponse;
import it.orbita.payroll.dto.SlipPension;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipTotals;
import it.orbita.payroll.model.MonthState;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableBuilder;

/** Totali di un mese, persona per persona: la base per F24, UniEmens e contabilita'. */
public final class PayrollTotals {

    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);

    private PayrollTotals() {}

    public static DataTable table(LocalDate month, List<SlipResponse> slips, PayrollMonthResponse state) {
        TableBuilder table = new TableBuilder("Totali dei cedolini", LABEL.format(month))
                .text("Persona")
                .text("Codice fiscale")
                .text("Cedolino")
                .money("Lordo")
                .money("Imponibile contributi")
                .money("Contributi dipendente")
                .money("Contributi azienda")
                .money("Indennità INPS anticipate")
                .money("Imponibile IRPEF")
                .money("IRPEF")
                .money("Addizionali")
                .money("Somma esente")
                .money("Trattamento integrativo")
                .money("Netto")
                .money("TFR maturato")
                .money("Fondo pensione, dipendente")
                .money("Fondo pensione, azienda")
                .money("Fondo pensione, TFR")
                .money("Costo azienda");
        for (SlipResponse slip : slips) {
            List<Object> cells = new ArrayList<>();
            cells.add(slip.employeeName());
            cells.add(slip.taxCode());
            cells.add(slip.kind().label());
            cells.addAll(amounts(slip));
            table.row(cells.toArray());
        }
        List<Object> totals = new ArrayList<>(Arrays.asList("Totale", null, null));
        for (int column = 0; column < amountsCount(); column++) {
            int index = column;
            totals.add(slips.stream().map(slip -> amounts(slip).get(index)).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        table.totals(totals.toArray());
        if (state.state() == MonthState.OPEN) {
            table.note("Il mese non è ancora chiuso: gli importi possono cambiare.");
        }
        if (!state.official()) {
            table.note("Mese di prova, senza valore ufficiale.");
        }
        return table.build();
    }

    private static int amountsCount() {
        return 16;
    }

    private static List<BigDecimal> amounts(SlipResponse slip) {
        SlipTotals t = slip.totals();
        SlipPension pension = slip.pension();
        return List.of(
                t.gross(),
                t.contributionBase(),
                t.contributions(),
                t.companyContributions(),
                lines(slip, "indennità INPS"),
                t.taxable(),
                t.netTax(),
                lines(slip, "ddizionale").negate(),
                lines(slip, "omma esente"),
                lines(slip, "rattamento integrativo"),
                t.net(),
                t.severance(),
                pension == null ? BigDecimal.ZERO : pension.employee(),
                pension == null ? BigDecimal.ZERO : pension.company(),
                pension == null ? BigDecimal.ZERO : pension.severance(),
                t.companyCost());
    }

    private static BigDecimal lines(SlipResponse slip, String text) {
        return slip.lines().stream()
                .filter(line -> line.label().contains(text))
                .map(SlipLineResponse::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
