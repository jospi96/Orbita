package it.orbita.report.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.SaleData;

/** Somma progressiva di vendite; gli importi si arrotondano solo leggendoli. */
public final class SalesTotals {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final Set<UUID> orders = new HashSet<>();
    private int pieces;
    private BigDecimal gross = BigDecimal.ZERO;
    private BigDecimal net = BigDecimal.ZERO;
    private BigDecimal cost = BigDecimal.ZERO;
    private BigDecimal netWithCost = BigDecimal.ZERO;
    private int linesWithoutCost;

    public void add(SoldLine sold) {
        addAmounts(
                sold.sale().orderId(),
                sold.line().quantity(),
                sold.line().gross(),
                sold.line().net());
        BigDecimal lineCost = sold.cost();
        if (lineCost == null) {
            linesWithoutCost++;
        } else {
            cost = cost.add(lineCost);
            netWithCost = netWithCost.add(sold.line().net());
        }
    }

    /** Ordine intero, con le spese accessorie. */
    public void add(SaleData sale) {
        int sold = sale.lines().stream().mapToInt(SaleData.Line::quantity).sum();
        addAmounts(sale.orderId(), sold, sale.gross(), sale.net());
    }

    private void addAmounts(UUID orderId, int sold, BigDecimal withVat, BigDecimal withoutVat) {
        orders.add(orderId);
        pieces += sold;
        gross = gross.add(withVat);
        net = net.add(withoutVat);
    }

    public int orders() {
        return orders.size();
    }

    public int pieces() {
        return pieces;
    }

    public BigDecimal gross() {
        return money(gross);
    }

    public BigDecimal net() {
        return money(net);
    }

    /** Costo delle righe che ne hanno uno. */
    public BigDecimal cost() {
        return money(cost);
    }

    public boolean hasAllCosts() {
        return linesWithoutCost == 0;
    }

    public int linesWithoutCost() {
        return linesWithoutCost;
    }

    /** Ricavi senza IVA meno costo, solo per le righe con un costo noto. */
    public BigDecimal margin() {
        return money(netWithCost.subtract(cost));
    }

    /** Margine sui ricavi senza IVA; nullo se non ci sono ricavi con un costo. */
    @Nullable
    public BigDecimal marginPercent() {
        return netWithCost.signum() == 0 ? null : percent(netWithCost.subtract(cost), netWithCost);
    }

    /** Parte di questi ricavi su {@code all}. */
    @Nullable
    public BigDecimal shareOf(SalesTotals all) {
        return all.gross.signum() == 0 ? null : percent(gross, all.gross);
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return part.multiply(HUNDRED).divide(whole, 1, RoundingMode.HALF_UP);
    }

    public static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
