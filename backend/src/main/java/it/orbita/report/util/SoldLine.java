package it.orbita.report.util;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.SaleData;
import it.orbita.product.dto.VariantSummary;

/**
 * Riga venduta con il suo costo.
 *
 * @param unitCost costo di un pezzo in euro; nullo se non si conosce
 * @param variant dati attuali del catalogo; nulli per le righe libere e gli articoli cancellati
 */
public record SoldLine(
        SaleData sale,
        SaleData.Line line,
        @Nullable BigDecimal unitCost,
        @Nullable VariantSummary variant) {

    @Nullable
    public BigDecimal cost() {
        return unitCost == null ? null : unitCost.multiply(BigDecimal.valueOf(line.costQuantity()));
    }
}
