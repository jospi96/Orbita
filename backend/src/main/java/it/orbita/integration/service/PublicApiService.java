package it.orbita.integration.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.ShipmentRequest;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.integration.dto.api.ApiOrder;
import it.orbita.integration.dto.api.ApiOrderSummary;
import it.orbita.integration.dto.api.ApiPage;
import it.orbita.integration.dto.api.ApiProduct;
import it.orbita.integration.dto.api.ApiProductSummary;
import it.orbita.integration.dto.api.ApiStock;
import it.orbita.integration.dto.api.ApiStockUpdate;
import it.orbita.integration.dto.api.ApiVariantUpdate;
import it.orbita.integration.dto.api.ApiWarehouse;
import it.orbita.product.model.ProductStatus;

/** Operazioni dell'API pubblica per l'azienda della chiave. */
public interface PublicApiService {

    ApiPage<ApiProductSummary> products(@Nullable String query, @Nullable ProductStatus status, int page, int size);

    ApiProduct product(UUID id);

    ApiProduct.Variant updateVariant(UUID variantId, ApiVariantUpdate request);

    List<ApiWarehouse> warehouses();

    ApiPage<ApiStock> stock(@Nullable String query, int page, int size);

    ApiStock stockOf(UUID variantId);

    ApiStock updateStock(UUID variantId, ApiStockUpdate request);

    ApiPage<ApiOrderSummary> orders(@Nullable OrderStatus status, @Nullable String query, int page, int size);

    ApiOrder order(UUID id);

    /** Segna una spedizione: la prima porta l'ordine in "spedito" e avvisa il cliente. */
    ApiOrder ship(UUID orderId, ShipmentRequest request);
}
