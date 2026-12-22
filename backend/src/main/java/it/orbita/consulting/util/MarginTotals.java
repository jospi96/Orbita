package it.orbita.consulting.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.jspecify.annotations.Nullable;

/** Somma progressiva di ore, ricavi e costi; gli importi si arrotondano solo leggendoli. */
public final class MarginTotals {

    private static final BigDecimal HUNDRED = new BigDecimal(100);

    private BigDecimal billableHours = BigDecimal.ZERO;
    private BigDecimal internalHours = BigDecimal.ZERO;
    private BigDecimal revenue = BigDecimal.ZERO;
    private BigDecimal cost = BigDecimal.ZERO;
    private BigDecimal expenses = BigDecimal.ZERO;
    private boolean costKnown = true;

    public void earn(BigDecimal amount) {
        revenue = revenue.add(amount);
    }

    /** @param hourlyCost nullo se quel giorno la persona non ha un contratto */
    public void work(BigDecimal hours, boolean onProject, @Nullable BigDecimal hourlyCost) {
        if (onProject) {
            billableHours = billableHours.add(hours);
        } else {
            internalHours = internalHours.add(hours);
        }
        if (hourlyCost == null) {
            costKnown = false;
        } else {
            cost = cost.add(hours.multiply(hourlyCost));
        }
    }

    /** Spese approvate: pesano tutte sul costo, e quelle riaddebitate anche sui ricavi. */
    public void spend(BigDecimal amount, BigDecimal rebillable) {
        expenses = expenses.add(amount);
        revenue = revenue.add(rebillable);
        cost = cost.add(amount);
    }

    public void add(MarginTotals other) {
        billableHours = billableHours.add(other.billableHours);
        internalHours = internalHours.add(other.internalHours);
        revenue = revenue.add(other.revenue);
        cost = cost.add(other.cost);
        expenses = expenses.add(other.expenses);
        costKnown &= other.costKnown;
    }

    public BigDecimal billableHours() {
        return billableHours;
    }

    public BigDecimal internalHours() {
        return internalHours;
    }

    /** Spese comprese nel costo. */
    public BigDecimal expenses() {
        return money(expenses);
    }

    public BigDecimal revenue() {
        return money(revenue);
    }

    /** Nullo se manca il costo di qualche ora: un margine calcolato a meta' ingannerebbe. */
    public @Nullable BigDecimal cost() {
        return costKnown ? money(cost) : null;
    }

    public @Nullable BigDecimal margin() {
        return costKnown ? money(revenue.subtract(cost)) : null;
    }

    public @Nullable BigDecimal marginPercent() {
        return costKnown ? percent(revenue.subtract(cost), revenue) : null;
    }

    /** Parte su totale, con un decimale; nullo se il totale e' zero. */
    public static @Nullable BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? null : part.multiply(HUNDRED).divide(whole, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
