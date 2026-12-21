package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;

/**
 * Riga della situazione di magazzino per una variante.
 *
 * @param productStatus stato del prodotto: dal magazzino si puo' pubblicare online se c'e' l'e-commerce
 * @param availableOnline pezzi vendibili nel negozio; nullo se la giacenza non e' seguita (illimitata)
 * @param low vero se la disponibilita' online e' alla soglia di riordino o sotto
 * @param value giacenza totale per costo medio ponderato, se il costo e' noto
 */
public record StockRowResponse(
        UUID variantId,
        UUID productId,
        String productCode,
        ProductType productType,
        ProductStatus productStatus,
        String variantCode,
        String title,
        String label,
        boolean trackStock,
        boolean allowBackorder,
        boolean trackLots,
        boolean trackExpiry,
        boolean trackSerials,
        int onHand,
        int reserved,
        @Nullable Integer availableOnline,
        @Nullable Integer reorderThreshold,
        boolean low,
        @Nullable BigDecimal averageCost,
        @Nullable BigDecimal value,
        List<WarehouseStock> warehouses) {}
