package it.orbita.inventory.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.InventorySettingsRepository;
import it.orbita.inventory.dao.PurchaseOrderLineRepository;
import it.orbita.inventory.dao.PurchaseOrderRepository;
import it.orbita.inventory.dao.SupplierItemRepository;
import it.orbita.inventory.dao.SupplierRepository;
import it.orbita.inventory.dao.WarehouseRepository;
import it.orbita.inventory.dto.ExportFile;
import it.orbita.inventory.dto.FromReorderRequest;
import it.orbita.inventory.dto.PurchaseOrderLineRequest;
import it.orbita.inventory.dto.PurchaseOrderLineResponse;
import it.orbita.inventory.dto.PurchaseOrderRequest;
import it.orbita.inventory.dto.PurchaseOrderResponse;
import it.orbita.inventory.dto.ReceiptLineRequest;
import it.orbita.inventory.dto.ReceiptRequest;
import it.orbita.inventory.entity.InventorySettings;
import it.orbita.inventory.entity.PurchaseOrder;
import it.orbita.inventory.entity.PurchaseOrderLine;
import it.orbita.inventory.entity.Supplier;
import it.orbita.inventory.entity.SupplierItem;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.PurchaseOrderStatus;
import it.orbita.inventory.service.PurchaseOrderService;
import it.orbita.inventory.service.ReorderService;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.inventory.util.PurchaseOrderCsv;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/**
 * Ordini ai fornitori. Il costo di riga, se manca, viene dal prezzo d'acquisto del fornitore; il
 * carico registra un movimento di carico per riga con il costo, che aggiorna il costo medio.
 */
@Service
@Transactional(readOnly = true)
class PurchaseOrderServiceImpl implements PurchaseOrderService {

    private final PurchaseOrderRepository orders;
    private final PurchaseOrderLineRepository lines;
    private final SupplierRepository suppliers;
    private final SupplierItemRepository supplierItems;
    private final WarehouseRepository warehouses;
    private final InventorySettingsRepository settings;
    private final ReorderService reorder;
    private final StockLedgerServiceImpl ledger;
    private final VariantLookupService variants;
    private final ActivityLog activities;

    PurchaseOrderServiceImpl(
            PurchaseOrderRepository orders,
            PurchaseOrderLineRepository lines,
            SupplierRepository suppliers,
            SupplierItemRepository supplierItems,
            WarehouseRepository warehouses,
            InventorySettingsRepository settings,
            ReorderService reorder,
            StockLedgerServiceImpl ledger,
            VariantLookupService variants,
            ActivityLog activities) {
        this.orders = orders;
        this.lines = lines;
        this.suppliers = suppliers;
        this.supplierItems = supplierItems;
        this.warehouses = warehouses;
        this.settings = settings;
        this.reorder = reorder;
        this.ledger = ledger;
        this.variants = variants;
        this.activities = activities;
    }

    @Override
    public List<PurchaseOrderResponse> list(@Nullable PurchaseOrderStatus status) {
        List<PurchaseOrder> found = status == null
                ? orders.findAllByOrderByCreatedAtDesc()
                : orders.findByStatusInOrderByCreatedAtDesc(List.of(status));
        return found.stream().map(this::toResponse).toList();
    }

    @Override
    public PurchaseOrderResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request) {
        supplier(request.supplierId());
        warehouse(request.warehouseId());
        PurchaseOrder order = new PurchaseOrder(nextNumber(), request.supplierId(), request.warehouseId());
        order.edit(request.warehouseId(), request.expectedOn(), request.note());
        orders.save(order);
        replaceLines(order, request.lines());
        activities.record("PURCHASE_ORDER_CREATED", "Ordine a fornitore " + order.getNumber() + " creato");
        return toResponse(order);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse update(UUID id, PurchaseOrderRequest request) {
        PurchaseOrder order = find(id);
        if (!order.getSupplierId().equals(request.supplierId())) {
            throw new BusinessRuleException(
                    InventoryErrorCode.INVALID_PURCHASE_ORDER, "Il fornitore di un ordine non si cambia");
        }
        warehouse(request.warehouseId());
        order.edit(request.warehouseId(), request.expectedOn(), request.note());
        lines.deleteAll(lines.findByOrderIdOrderByCreatedAtAsc(id));
        lines.flush();
        replaceLines(order, request.lines());
        return toResponse(order);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse fromReorder(FromReorderRequest request) {
        List<PurchaseOrderLineRequest> suggested = reorder.report().rows().stream()
                .filter(r -> request.supplierId().equals(r.supplierId()))
                .map(r -> new PurchaseOrderLineRequest(r.variantId(), r.suggested(), r.purchasePrice()))
                .toList();
        if (suggested.isEmpty()) {
            throw new BusinessRuleException(
                    InventoryErrorCode.INVALID_PURCHASE_ORDER, "Niente da riordinare per questo fornitore");
        }
        return create(new PurchaseOrderRequest(request.supplierId(), request.warehouseId(), null, null, suggested));
    }

    @Override
    @Transactional
    public PurchaseOrderResponse send(UUID id) {
        PurchaseOrder order = find(id);
        order.send();
        activities.record("PURCHASE_ORDER_SENT", "Ordine a fornitore " + order.getNumber() + " inviato");
        return toResponse(order);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse cancel(UUID id) {
        PurchaseOrder order = find(id);
        order.cancel();
        activities.record("PURCHASE_ORDER_CANCELLED", "Ordine a fornitore " + order.getNumber() + " annullato");
        return toResponse(order);
    }

    @Override
    @Transactional
    public PurchaseOrderResponse receive(UUID id, ReceiptRequest request) {
        PurchaseOrder order = find(id);
        order.requireReceivable();
        Map<UUID, PurchaseOrderLine> byId = lines.findByOrderIdOrderByCreatedAtAsc(id).stream()
                .collect(Collectors.toMap(PurchaseOrderLine::getId, Function.identity()));
        Map<UUID, Snapshot> snapshots = ledger.snapshots(variants.find(byId.values().stream()
                .map(PurchaseOrderLine::getVariantId)
                .distinct()
                .toList()));
        for (ReceiptLineRequest arrived : request.lines()) {
            PurchaseOrderLine line = byId.get(arrived.lineId());
            if (line == null) {
                throw new BusinessRuleException(
                        InventoryErrorCode.INVALID_PURCHASE_ORDER,
                        "Riga non presente nell'ordine " + order.getNumber());
            }
            if (arrived.quantity() > line.getMissing()) {
                throw new BusinessRuleException(
                        InventoryErrorCode.INVALID_PURCHASE_ORDER,
                        "Per la riga ne mancano " + line.getMissing() + ", non " + arrived.quantity());
            }
            Snapshot snapshot = snapshots.get(line.getVariantId());
            if (snapshot == null) {
                throw new BusinessRuleException(InventoryErrorCode.UNKNOWN_VARIANT, "Variante dell'ordine inesistente");
            }
            ledger.apply(
                    snapshot,
                    order.getWarehouseId(),
                    MovementType.RECEIPT,
                    arrived.quantity(),
                    line.getUnitCost(),
                    order.getNumber(),
                    null,
                    new LotServiceImpl.Tracking(arrived.lotCode(), arrived.expiresOn(), arrived.serialsOrEmpty()));
            line.receive(arrived.quantity());
        }
        order.received(byId.values().stream().allMatch(l -> l.getMissing() == 0));
        activities.record("PURCHASE_ORDER_RECEIVED", "Merce ricevuta per l'ordine a fornitore " + order.getNumber());
        return toResponse(order);
    }

    // --- supporto -----------------------------------------------------------------------------

    private void replaceLines(PurchaseOrder order, List<PurchaseOrderLineRequest> requested) {
        List<UUID> variantIds = requested.stream()
                .map(PurchaseOrderLineRequest::variantId)
                .distinct()
                .toList();
        if (variantIds.size() != requested.size()) {
            throw new BusinessRuleException(
                    InventoryErrorCode.INVALID_PURCHASE_ORDER, "Una variante compare in piu' righe dell'ordine");
        }
        if (variants.find(variantIds).size() != variantIds.size()) {
            throw new BusinessRuleException(InventoryErrorCode.UNKNOWN_VARIANT, "Una variante dell'ordine non esiste");
        }
        Map<UUID, SupplierItem> items = supplierItems.findBySupplierId(order.getSupplierId()).stream()
                .collect(Collectors.toMap(SupplierItem::getVariantId, Function.identity()));
        for (PurchaseOrderLineRequest r : requested) {
            SupplierItem item = items.get(r.variantId());
            BigDecimal cost = r.unitCost() != null ? r.unitCost() : item == null ? null : item.getPurchasePrice();
            lines.save(new PurchaseOrderLine(
                    order.getId(), r.variantId(), item == null ? null : item.getSupplierCode(), r.quantity(), cost));
        }
    }

    private String nextNumber() {
        InventorySettings current = settings.findFirstByOrderByCreatedAtAsc().orElseGet(InventorySettings::new);
        String number = current.nextPurchaseOrderNumber();
        settings.save(current);
        return number;
    }

    private PurchaseOrder find(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ordine al fornitore", id));
    }

    private Supplier supplier(UUID id) {
        return suppliers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Fornitore", id));
    }

    @Override
    public ExportFile exportCsv(UUID id) {
        PurchaseOrder order = find(id);
        Supplier supplier = supplier(order.getSupplierId());
        PurchaseOrderResponse response = toResponse(order);
        Map<UUID, VariantSummary> byVariant =
                variants
                        .find(response.lines().stream()
                                .map(PurchaseOrderLineResponse::variantId)
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        String content = new PurchaseOrderCsv(
                        supplier.getOrderSeparator(),
                        supplier.isOrderDecimalComma(),
                        supplier.isOrderHeader(),
                        SupplierServiceImpl.columnsOf(supplier))
                .write(response, byVariant);
        return new ExportFile("ordine-" + order.getNumber() + ".csv", content);
    }

    private Warehouse warehouse(UUID id) {
        return warehouses.findById(id).orElseThrow(() -> new ResourceNotFoundException("Magazzino", id));
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder order) {
        List<PurchaseOrderLine> own = lines.findByOrderIdOrderByCreatedAtAsc(order.getId());
        List<VariantSummary> found =
                variants.find(own.stream().map(PurchaseOrderLine::getVariantId).toList());
        Map<UUID, VariantSummary> variantMap =
                found.stream().collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        Map<UUID, Snapshot> snapshots = ledger.snapshots(found);
        Supplier supplier = supplier(order.getSupplierId());
        Warehouse warehouse = warehouse(order.getWarehouseId());
        BigDecimal total = own.stream()
                .filter(l -> l.getUnitCost() != null)
                .map(l -> l.getUnitCost().multiply(BigDecimal.valueOf(l.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        List<PurchaseOrderLineResponse> lineResponses = own.stream()
                .map(l -> {
                    VariantSummary v = variantMap.get(l.getVariantId());
                    Snapshot s = snapshots.get(l.getVariantId());
                    return new PurchaseOrderLineResponse(
                            l.getId(),
                            l.getVariantId(),
                            v == null ? "?" : v.code(),
                            v == null ? "" : v.title(),
                            v == null ? "" : v.label(),
                            l.getSupplierCode(),
                            l.getQuantity(),
                            l.getReceivedQuantity(),
                            l.getUnitCost(),
                            s != null && s.trackLots(),
                            s != null && s.trackExpiry(),
                            s != null && s.trackSerials());
                })
                .toList();
        return new PurchaseOrderResponse(
                order.getId(),
                order.getNumber(),
                supplier.getId(),
                supplier.getName(),
                supplier.getEmail(),
                warehouse.getId(),
                warehouse.getName(),
                order.getStatus(),
                order.getExpectedOn(),
                order.getNote(),
                order.getCreatedAt(),
                total,
                lineResponses);
    }
}
