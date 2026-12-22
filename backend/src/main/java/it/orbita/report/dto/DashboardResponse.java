package it.orbita.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.report.model.Granularity;

/**
 * Numeri e serie per i grafici, in euro.
 *
 * @param previous gli stessi totali nel periodo di pari durata subito prima
 */
public record DashboardResponse(
        LocalDate from,
        LocalDate to,
        Granularity granularity,
        PeriodTotals current,
        PeriodTotals previous,
        List<SalesPoint> series,
        List<SalesSlice> products,
        List<SalesSlice> categories,
        List<SalesSlice> brands,
        List<SalesSlice> channels,
        List<SalesSlice> countries,
        StockTotals stock) {

    /**
     * @param sales incassato al netto dei rimborsi, IVA compresa
     * @param margin margine sui prodotti con un costo noto
     * @param marginPercent margine sui ricavi senza IVA; nullo se nessun prodotto ha un costo
     */
    public record PeriodTotals(
            BigDecimal sales,
            int orders,
            int pieces,
            BigDecimal averageOrder,
            BigDecimal margin,
            @Nullable BigDecimal marginPercent) {}

    /** Un intervallo del periodo. */
    public record SalesPoint(LocalDate start, String label, BigDecimal sales, int orders) {}

    /** Una voce di un grafico a barre. */
    public record SalesSlice(String label, BigDecimal sales, int pieces) {}

    /**
     * @param staleValue valore al costo medio della merce ferma
     * @param expiringLots lotti che scadono entro 30 giorni o gia' scaduti
     */
    public record StockTotals(
            BigDecimal value, int lowStock, int staleProducts, BigDecimal staleValue, int expiringLots) {}
}
