package it.orbita.integration.service.impl;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.OrderPageResponse;
import it.orbita.ecommerce.dto.OrderQuery;
import it.orbita.ecommerce.dto.ShipmentRequest;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.ecommerce.service.OrderFulfillmentService;
import it.orbita.integration.dto.api.ApiOrder;
import it.orbita.integration.dto.api.ApiOrderSummary;
import it.orbita.integration.dto.api.ApiPage;
import it.orbita.integration.dto.api.ApiProduct;
import it.orbita.integration.dto.api.ApiProductSummary;
import it.orbita.integration.dto.api.ApiStock;
import it.orbita.integration.dto.api.ApiStockUpdate;
import it.orbita.integration.dto.api.ApiVariantUpdate;
import it.orbita.integration.dto.api.ApiWarehouse;
import it.orbita.integration.service.PublicApiService;
import it.orbita.integration.util.ApiMapper;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.StockPageResponse;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.WarehouseService;
import it.orbita.product.dto.ProductPageResponse;
import it.orbita.product.dto.VariantRequest;
import it.orbita.product.dto.VariantResponse;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.model.ProductStatus;
import it.orbita.product.service.ProductService;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

/** Non ha regole sue: ogni operazione passa dai service che usa anche il back office. */
@Service
@Transactional(readOnly = true)
class PublicApiServiceImpl implements PublicApiService {

    private static final String NOTE = "Da API";

    private final ProductService products;
    private final VariantLookupService variants;
    private final StockService stock;
    private final WarehouseService warehouses;
    private final OrderAdminService orders;
    private final OrderFulfillmentService fulfillment;

    PublicApiServiceImpl(
            ProductService products,
            VariantLookupService variants,
            StockService stock,
            WarehouseService warehouses,
            OrderAdminService orders,
            OrderFulfillmentService fulfillment) {
        this.products = products;
        this.variants = variants;
        this.stock = stock;
        this.warehouses = warehouses;
        this.orders = orders;
        this.fulfillment = fulfillment;
    }

    @Override
    public ApiPage<ApiProductSummary> products(
            @Nullable String query, @Nullable ProductStatus status, int page, int size) {
        ProductPageResponse found = products.search(query, status, null, page, size);
        return new ApiPage<>(
                found.items().stream().map(ApiMapper::summary).toList(), found.total(), found.page(), found.size());
    }

    @Override
    public ApiProduct product(UUID id) {
        return ApiMapper.product(products.get(id));
    }

    @Override
    @Transactional
    public ApiProduct.Variant updateVariant(UUID variantId, ApiVariantUpdate request) {
        UUID productId = variant(variantId).productId();
        VariantResponse current = products.get(productId).variants().stream()
                .filter(candidate -> candidate.id().equals(variantId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Variante", variantId));
        VariantRequest change = new VariantRequest(
                current.code(),
                request.barcode() == null ? current.barcode() : request.barcode(),
                request.price() == null ? current.price() : request.price(),
                request.active() == null ? current.active() : request.active(),
                current.weightGrams());
        return ApiMapper.variant(products.updateVariant(productId, variantId, change));
    }

    @Override
    public List<ApiWarehouse> warehouses() {
        return warehouses.list().stream()
                .map(w -> new ApiWarehouse(w.id(), w.name(), w.sellOnline(), w.active()))
                .toList();
    }

    @Override
    public ApiPage<ApiStock> stock(@Nullable String query, int page, int size) {
        StockPageResponse found = stock.overview(query, page, size);
        return new ApiPage<>(
                found.items().stream().map(ApiMapper::stock).toList(), found.total(), found.page(), found.size());
    }

    @Override
    public ApiStock stockOf(UUID variantId) {
        return ApiMapper.stock(stock.row(variantId));
    }

    @Override
    @Transactional
    public ApiStock updateStock(UUID variantId, ApiStockUpdate request) {
        variant(variantId);
        String note = Strings.trimToNull(request.note());
        stock.record(new MovementRequest(
                MovementType.ADJUSTMENT,
                request.warehouseId(),
                variantId,
                request.onHand(),
                null,
                note == null ? NOTE : NOTE + ": " + note,
                null,
                null,
                null));
        return stockOf(variantId);
    }

    @Override
    public ApiPage<ApiOrderSummary> orders(@Nullable OrderStatus status, @Nullable String query, int page, int size) {
        OrderPageResponse found = orders.search(OrderQuery.of(status, query), page, size);
        return new ApiPage<>(
                found.items().stream().map(ApiMapper::summary).toList(), found.total(), found.page(), found.size());
    }

    @Override
    public ApiOrder order(UUID id) {
        return ApiMapper.order(orders.get(id));
    }

    @Override
    @Transactional
    public ApiOrder ship(UUID orderId, ShipmentRequest request) {
        return ApiMapper.order(fulfillment.ship(orderId, request).order());
    }

    private VariantSummary variant(UUID id) {
        return variants.find(List.of(id)).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Variante", id));
    }
}
