package it.orbita.payroll.util;

import java.math.BigDecimal;
import java.util.List;

import it.orbita.payroll.entity.PayItem;
import it.orbita.payroll.model.PayItemKind;
import it.orbita.payroll.model.PayItemUnit;

/** Voci di paga piu' comuni, da cui parte ogni azienda. */
public final class DefaultItems {

    /** Voce usata dalle correzioni dei mesi chiusi. */
    public static final String CORRECTION = "Conguaglio di un mese chiuso";

    private DefaultItems() {}

    public static PayItem correction() {
        return amount(CORRECTION, PayItemKind.EARNING, true, true, true);
    }

    public static List<PayItem> all() {
        return List.of(
                hours("Straordinario 15%", "115"),
                hours("Straordinario 25%", "125"),
                hours("Straordinario festivo 50%", "150"),
                hours("Festività non goduta", "100"),
                amount("Premio", PayItemKind.EARNING, true, true, true),
                amount("Una tantum", PayItemKind.EARNING, true, true, false),
                amount("Arretrati", PayItemKind.EARNING, true, true, true),
                amount("Fringe benefit tassato", PayItemKind.EARNING, true, true, true),
                amount("Rimborso esente", PayItemKind.EARNING, false, false, false),
                amount("Acconto già pagato", PayItemKind.DEDUCTION, false, false, false),
                amount("Trattenuta", PayItemKind.DEDUCTION, false, false, false),
                amount("Quota sindacale", PayItemKind.DEDUCTION, false, false, false));
    }

    private static PayItem hours(String name, String percent) {
        return item(new PayItem.Details(
                name, PayItemKind.EARNING, PayItemUnit.HOURS, new BigDecimal(percent), true, true, false, true));
    }

    private static PayItem amount(
            String name, PayItemKind kind, boolean contributed, boolean taxed, boolean severance) {
        return item(new PayItem.Details(
                name, kind, PayItemUnit.AMOUNT, new BigDecimal(100), contributed, taxed, severance, true));
    }

    private static PayItem item(PayItem.Details details) {
        PayItem item = new PayItem();
        item.update(details);
        return item;
    }
}
