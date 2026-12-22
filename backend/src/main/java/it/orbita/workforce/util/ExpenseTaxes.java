package it.orbita.workforce.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import it.orbita.workforce.entity.ExpenseItem;
import it.orbita.workforce.entity.ExpenseReport;
import it.orbita.workforce.entity.ExpenseSettings;
import it.orbita.workforce.model.ExpenseKind;
import it.orbita.workforce.model.TripArea;

/**
 * Parte tassata di un rimborso, secondo le regole sulle trasferte: l'indennita' e' esente fino a un limite
 * giornaliero, ridotto di un terzo se si rimborsa il vitto o l'alloggio e di due terzi se tutti e due; vitto,
 * alloggio e taxi in Italia sono esenti solo se pagati con un mezzo tracciabile.
 */
public final class ExpenseTaxes {

    private static final BigDecimal THREE = new BigDecimal(3);

    private ExpenseTaxes() {}

    public static BigDecimal taxable(ExpenseReport report, ExpenseSettings settings) {
        BigDecimal taxable = report.getItems().stream()
                .filter(item -> taxed(item, report.getArea()))
                .map(ExpenseItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int thirds = 3;
        for (ExpenseKind kind : List.of(ExpenseKind.MEALS, ExpenseKind.LODGING)) {
            if (report.getItems().stream().anyMatch(item -> item.getKind() == kind)) {
                thirds--;
            }
        }
        BigDecimal exempt = settings.exempt(report.getArea())
                .multiply(report.getAllowanceDays())
                .multiply(BigDecimal.valueOf(thirds))
                .divide(THREE, 2, RoundingMode.HALF_UP);
        return taxable.add(report.getAllowance().subtract(exempt).max(BigDecimal.ZERO));
    }

    private static boolean taxed(ExpenseItem item, TripArea area) {
        boolean stay = item.getKind() == ExpenseKind.MEALS || item.getKind() == ExpenseKind.LODGING;
        return switch (area) {
            case ABROAD -> false;
            case SAME_TOWN -> stay || item.getKind().needsTraceablePayment() && !item.isTraceable();
            case NONE, ITALY -> item.getKind().needsTraceablePayment() && !item.isTraceable();
        };
    }
}
