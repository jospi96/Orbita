package it.orbita.inventory.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.InventoryItemRepository;
import it.orbita.inventory.dao.PurchaseOrderLineRepository;
import it.orbita.inventory.dao.PurchaseOrderRepository;
import it.orbita.inventory.dao.StockLevelRepository;
import it.orbita.inventory.dao.StockMovementRepository;
import it.orbita.inventory.dao.SupplierItemRepository;
import it.orbita.inventory.dao.SupplierRepository;
import it.orbita.inventory.dao.WarehouseRepository;
import it.orbita.inventory.dto.InventorySettingsResponse;
import it.orbita.inventory.dto.ReorderResponse;
import it.orbita.inventory.dto.ReorderRow;
import it.orbita.inventory.entity.InventoryItem;
import it.orbita.inventory.entity.PurchaseOrder;
import it.orbita.inventory.entity.PurchaseOrderLine;
import it.orbita.inventory.entity.Supplier;
import it.orbita.inventory.entity.SupplierItem;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.model.PurchaseOrderStatus;
import it.orbita.inventory.service.InventorySettingsService;
import it.orbita.inventory.service.ReorderService;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;

/**
 * Report di riordino. Per ogni variante che segue la giacenza: media giornaliera delle vendite nel
 * periodo, giorni di copertura della giacenza libera e quantita' suggerita = vendite attese nei
 * giorni di consegna piu' la scorta di sicurezza (e almeno la soglia di riordino + 1), meno la
 * giacenza libera e la merce gia' ordinata.
 */
@Service
@Transactional(readOnly = true)
class ReorderServiceImpl implements ReorderService {

    private static final String BOM = "\uFEFF";

    private final StockLedgerServiceImpl ledger;
    private final VariantLookupService variants;
    private final InventorySettingsService settings;
    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final InventoryItemRepository items;
    private final SupplierItemRepository supplierItems;
    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderLineRepository orderLines;
    private final WarehouseRepository warehouses;
    private final Clock clock;

    ReorderServiceImpl(
            StockLedgerServiceImpl ledger,
            VariantLookupService variants,
            InventorySettingsService settings,
            StockLevelRepository levels,
            StockMovementRepository movements,
            InventoryItemRepository items,
            SupplierItemRepository supplierItems,
            SupplierRepository suppliers,
            PurchaseOrderRepository orders,
            PurchaseOrderLineRepository orderLines,
            WarehouseRepository warehouses,
            Clock clock) {
        this.ledger = ledger;
        this.variants = variants;
        this.settings = settings;
        this.levels = levels;
        this.movements = movements;
        this.items = items;
        this.supplierItems = supplierItems;
        this.suppliers = suppliers;
        this.orders = orders;
        this.orderLines = orderLines;
        this.warehouses = warehouses;
        this.clock = clock;
    }

    @Override
    public ReorderResponse report() {
        InventorySettingsResponse config = settings.get();
        Map<UUID, Integer> sales = new HashMap<>();
        for (Object[] row : movements.salesSince(clock.instant().minus(Duration.ofDays(config.reorderPeriodDays())))) {
            sales.put((UUID) row[0], ((Number) row[1]).intValue());
        }
        Set<UUID> candidates = new HashSet<>(levels.stockedVariantIds());
        items.findByReorderThresholdNotNull().stream()
                .map(InventoryItem::getVariantId)
                .forEach(candidates::add);
        candidates.addAll(sales.keySet());
        List<VariantSummary> found = variants.find(candidates).stream()
                .filter(VariantSummary::active)
                .toList();
        Map<UUID, Snapshot> snapshots = ledger.snapshots(found);
        Map<UUID, SupplierItem> supplierOf = preferredSuppliers(candidates);
        Map<UUID, String> supplierNames =
                suppliers.findAll().stream().collect(Collectors.toMap(Supplier::getId, Supplier::getName));
        Map<UUID, Integer> incoming = incoming();
        List<Warehouse> active =
                warehouses.findAll().stream().filter(Warehouse::isActive).toList();
        return new ReorderResponse(
                config.reorderPeriodDays(),
                config.safetyDays(),
                found.stream()
                        .map(v -> row(
                                snapshots.get(v.id()),
                                supplierOf.get(v.id()),
                                supplierNames,
                                active,
                                sales.getOrDefault(v.id(), 0),
                                incoming.getOrDefault(v.id(), 0),
                                config))
                        .filter(Objects::nonNull)
                        .sorted(Comparator.comparing(
                                        (ReorderRow r) -> r.supplierName() == null ? "\uFFFF" : r.supplierName())
                                .thenComparing(ReorderRow::variantCode))
                        .toList());
    }

    @Override
    public String csv(@Nullable UUID supplierId) {
        StringBuilder out = new StringBuilder(BOM)
                .append("codice_fornitore;codice_variante;descrizione;quantita;prezzo_unitario\n");
        for (ReorderRow r : report().rows()) {
            if (!Objects.equals(r.supplierId(), supplierId)) {
                continue;
            }
            String description = r.label().isEmpty() ? r.title() : r.title() + " " + r.label();
            out.append(cell(r.supplierCode()))
                    .append(';')
                    .append(cell(r.variantCode()))
                    .append(';')
                    .append(cell(description))
                    .append(';')
                    .append(r.suggested())
                    .append(';')
                    .append(
                            r.purchasePrice() == null
                                    ? ""
                                    : r.purchasePrice()
                                            .setScale(2, RoundingMode.HALF_UP)
                                            .toPlainString()
                                            .replace('.', ','))
                    .append('\n');
        }
        return out.toString();
    }

    private @Nullable ReorderRow row(
            @Nullable Snapshot s,
            @Nullable SupplierItem supplier,
            Map<UUID, String> supplierNames,
            List<Warehouse> active,
            int sold,
            int incoming,
            InventorySettingsResponse config) {
        if (s == null || !s.trackStock()) {
            return null;
        }
        int available = active.stream().mapToInt(w -> s.free(w.getId())).sum();
        BigDecimal daily = BigDecimal.valueOf(sold)
                .divide(BigDecimal.valueOf(config.reorderPeriodDays()), 2, RoundingMode.HALF_UP);
        int lead = supplier == null ? 0 : supplier.getLeadTimeDays();
        int target = BigDecimal.valueOf(sold)
                .multiply(BigDecimal.valueOf((long) lead + config.safetyDays()))
                .divide(BigDecimal.valueOf(config.reorderPeriodDays()), 0, RoundingMode.CEILING)
                .intValue();
        Integer threshold = s.threshold();
        if (threshold != null) {
            target = Math.max(target, threshold + 1);
        }
        int suggested = Math.max(target - available - incoming, 0);
        if (suggested == 0) {
            return null;
        }
        Integer coverage = sold == 0
                ? null
                : (int) Math.floor(Math.max(available, 0) * (double) config.reorderPeriodDays() / sold);
        VariantSummary v = s.variant();
        return new ReorderRow(
                v.id(),
                v.code(),
                v.title(),
                v.label(),
                supplier == null ? null : supplier.getSupplierId(),
                supplier == null ? null : supplierNames.get(supplier.getSupplierId()),
                supplier == null ? null : supplier.getSupplierCode(),
                supplier == null ? null : supplier.getPurchasePrice(),
                lead,
                available,
                incoming,
                daily,
                coverage,
                threshold,
                suggested);
    }

    /** Fornitore abituale di ogni variante, altrimenti quello con il prezzo piu' basso. */
    private Map<UUID, SupplierItem> preferredSuppliers(Set<UUID> variantIds) {
        Map<UUID, SupplierItem> result = new HashMap<>();
        Comparator<SupplierItem> best = Comparator.comparing((SupplierItem i) -> !i.isPreferred())
                .thenComparing(
                        i -> i.getPurchasePrice() == null ? BigDecimal.valueOf(Long.MAX_VALUE) : i.getPurchasePrice());
        supplierItems.findByVariantIdIn(variantIds).stream()
                .collect(Collectors.groupingBy(SupplierItem::getVariantId))
                .forEach((variantId, list) ->
                        result.put(variantId, list.stream().min(best).orElseThrow()));
        return result;
    }

    /** Pezzi ordinati ai fornitori e non ancora arrivati, per variante. */
    private Map<UUID, Integer> incoming() {
        List<UUID> open = orders
                .findByStatusInOrderByCreatedAtDesc(List.of(PurchaseOrderStatus.SENT, PurchaseOrderStatus.PARTIAL))
                .stream()
                .map(PurchaseOrder::getId)
                .toList();
        if (open.isEmpty()) {
            return Map.of();
        }
        return orderLines.findByOrderIdIn(open).stream()
                .collect(Collectors.groupingBy(
                        PurchaseOrderLine::getVariantId, Collectors.summingInt(PurchaseOrderLine::getMissing)));
    }

    private static String cell(@Nullable String value) {
        if (value == null) {
            return "";
        }
        return value.contains(";") || value.contains("\"") || value.contains("\n")
                ? "\"" + value.replace("\"", "\"\"") + "\""
                : value;
    }
}
