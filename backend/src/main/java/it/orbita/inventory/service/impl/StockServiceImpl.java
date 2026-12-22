package it.orbita.inventory.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.InventoryItemRepository;
import it.orbita.inventory.dao.SerialNumberRepository;
import it.orbita.inventory.dao.StockLevelRepository;
import it.orbita.inventory.dao.StockLotRepository;
import it.orbita.inventory.dao.StockMovementRepository;
import it.orbita.inventory.dao.StockPolicyRepository;
import it.orbita.inventory.dao.WarehouseRepository;
import it.orbita.inventory.dto.Availability;
import it.orbita.inventory.dto.InventorySummaryResponse;
import it.orbita.inventory.dto.LotResponse;
import it.orbita.inventory.dto.MovementPageResponse;
import it.orbita.inventory.dto.MovementRequest;
import it.orbita.inventory.dto.MovementResponse;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.inventory.dto.StockPageResponse;
import it.orbita.inventory.dto.StockPolicyRequest;
import it.orbita.inventory.dto.StockPolicyResponse;
import it.orbita.inventory.dto.StockRowResponse;
import it.orbita.inventory.dto.ThresholdRequest;
import it.orbita.inventory.dto.TransferRequest;
import it.orbita.inventory.dto.WarehouseStock;
import it.orbita.inventory.entity.InventoryItem;
import it.orbita.inventory.entity.SerialNumber;
import it.orbita.inventory.entity.StockLevel;
import it.orbita.inventory.entity.StockLot;
import it.orbita.inventory.entity.StockMovement;
import it.orbita.inventory.entity.StockPolicy;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.SerialStatus;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.product.dto.VariantPageResponse;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Situazione di magazzino, movimenti manuali e regole per prodotto e variante. */
@Service
@Transactional(readOnly = true)
class StockServiceImpl implements StockService {

    private static final int MAX_PAGE_SIZE = 100;

    private final StockLedgerServiceImpl ledger;
    private final VariantLookupService variants;
    private final WarehouseRepository warehouses;
    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final InventoryItemRepository items;
    private final StockPolicyRepository policies;
    private final LotServiceImpl lots;
    private final StockLotRepository lotRepository;
    private final SerialNumberRepository serialRepository;
    private final ActivityLog activities;
    private final Clock clock;

    StockServiceImpl(
            StockLedgerServiceImpl ledger,
            VariantLookupService variants,
            WarehouseRepository warehouses,
            StockLevelRepository levels,
            StockMovementRepository movements,
            InventoryItemRepository items,
            StockPolicyRepository policies,
            LotServiceImpl lots,
            StockLotRepository lotRepository,
            SerialNumberRepository serialRepository,
            ActivityLog activities,
            Clock clock) {
        this.ledger = ledger;
        this.variants = variants;
        this.warehouses = warehouses;
        this.levels = levels;
        this.movements = movements;
        this.items = items;
        this.policies = policies;
        this.lots = lots;
        this.lotRepository = lotRepository;
        this.serialRepository = serialRepository;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public StockPageResponse overview(@Nullable String query, int page, int size) {
        VariantPageResponse found = variants.search(query, page, size);
        Map<UUID, Snapshot> snapshots = ledger.snapshots(found.items());
        List<Warehouse> online = ledger.onlineWarehouses();
        List<StockRowResponse> rows = found.items().stream()
                .map(v -> toRow(snapshots.get(v.id()), online))
                .toList();
        return new StockPageResponse(rows, found.total(), found.page(), found.size());
    }

    @Override
    public StockRowResponse row(UUID variantId) {
        return toRow(snapshot(variantId), ledger.onlineWarehouses());
    }

    @Override
    public Map<UUID, BigDecimal> averageCosts(Collection<UUID> variantIds) {
        return items.findByVariantIdIn(variantIds).stream()
                .filter(item -> item.getAverageCost() != null)
                .collect(Collectors.toMap(InventoryItem::getVariantId, InventoryItem::getAverageCost));
    }

    @Override
    public InventorySummaryResponse summary() {
        BigDecimal value = BigDecimal.ZERO;
        List<InventoryItem> costed = items.findByAverageCostNotNull();
        if (!costed.isEmpty()) {
            Map<UUID, BigDecimal> costs = costed.stream()
                    .collect(Collectors.toMap(InventoryItem::getVariantId, InventoryItem::getAverageCost));
            for (StockLevel level : levels.findByVariantIdIn(costs.keySet())) {
                if (level.getOnHand() > 0) {
                    value = value.add(costs.get(level.getVariantId()).multiply(BigDecimal.valueOf(level.getOnHand())));
                }
            }
        }
        List<UUID> watched = items.findByReorderThresholdNotNull().stream()
                .map(InventoryItem::getVariantId)
                .toList();
        List<Warehouse> online = ledger.onlineWarehouses();
        int low = (int) ledger.snapshots(variants.find(watched)).values().stream()
                .filter(s -> isLow(s, online))
                .count();
        return new InventorySummaryResponse(
                value.setScale(2, RoundingMode.HALF_UP),
                low,
                warehouses.findAll().size());
    }

    @Override
    public MovementPageResponse movements(@Nullable UUID variantId, @Nullable UUID warehouseId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<StockMovement> found = movements.search(variantId, warehouseId, pageRequest);
        return new MovementPageResponse(
                toResponses(found.getContent()), found.getTotalElements(), found.getNumber(), found.getSize());
    }

    @Override
    @Transactional
    public MovementResponse record(MovementRequest request) {
        Warehouse warehouse = warehouse(request.warehouseId());
        Snapshot before = snapshot(request.variantId());
        int delta = switch (request.type()) {
            case RECEIPT, RETURN -> positive(request.quantity());
            case ADJUSTMENT -> request.quantity() - before.onHand().getOrDefault(warehouse.getId(), 0);
            default ->
                throw new BusinessRuleException(
                        InventoryErrorCode.INVALID_MOVEMENT, "Movimento non registrabile a mano: " + request.type());
        };
        BigDecimal cost = request.type() == MovementType.RECEIPT ? request.unitCost() : null;
        var tracking = new LotServiceImpl.Tracking(request.lotCode(), request.expiresOn(), request.serialsOrEmpty());
        StockMovement movement =
                ledger.apply(before, warehouse.getId(), request.type(), delta, cost, null, request.note(), tracking);
        ledger.warnIfLow(before);
        activities.record(
                "STOCK_MOVED",
                movementName(request.type()) + " di " + before.variant().code() + " in " + warehouse.getName() + ": "
                        + (delta > 0 ? "+" : "") + delta);
        return toResponses(List.of(movement)).getFirst();
    }

    @Override
    @Transactional
    public List<MovementResponse> transfer(TransferRequest request) {
        if (request.fromWarehouseId().equals(request.toWarehouseId())) {
            throw new BusinessRuleException(
                    InventoryErrorCode.INVALID_MOVEMENT, "Scegli due magazzini diversi per il trasferimento");
        }
        Warehouse from = warehouse(request.fromWarehouseId());
        Warehouse to = warehouse(request.toWarehouseId());
        Snapshot before = snapshot(request.variantId());
        if (before.free(from.getId()) < request.quantity()) {
            throw new BusinessRuleException(
                    InventoryErrorCode.INSUFFICIENT_STOCK,
                    "Nel magazzino " + from.getName() + " ci sono solo " + Math.max(before.free(from.getId()), 0)
                            + " pezzi liberi");
        }
        String reference =
                "TRASF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        StockMovement out = ledger.apply(
                before,
                from.getId(),
                MovementType.TRANSFER_OUT,
                -request.quantity(),
                null,
                reference,
                request.note(),
                LotServiceImpl.Tracking.NONE);
        StockMovement in = ledger.apply(
                before,
                to.getId(),
                MovementType.TRANSFER_IN,
                request.quantity(),
                null,
                reference,
                request.note(),
                LotServiceImpl.Tracking.NONE);
        lots.move(before, from.getId(), to.getId(), request.quantity());
        ledger.warnIfLow(before);
        activities.record(
                "STOCK_MOVED",
                "Trasferimento di " + before.variant().code() + " da " + from.getName() + " a " + to.getName() + ": "
                        + request.quantity());
        return toResponses(List.of(out, in));
    }

    @Override
    @Transactional
    public StockPolicyResponse updatePolicy(UUID productId, StockPolicyRequest request) {
        StockPolicy policy = policies.findByProductId(productId).orElseGet(() -> new StockPolicy(productId));
        policy.update(
                request.trackStock(),
                request.allowBackorder(),
                request.trackLots(),
                request.trackExpiry(),
                request.trackSerials());
        return toResponse(policies.save(policy));
    }

    @Override
    @Transactional
    public StockRowResponse updateThreshold(UUID variantId, ThresholdRequest request) {
        snapshot(variantId);
        InventoryItem item = items.findByVariantId(variantId).orElseGet(() -> new InventoryItem(variantId));
        item.changeThreshold(request.reorderThreshold());
        items.save(item);
        return toRow(snapshot(variantId), ledger.onlineWarehouses());
    }

    @Override
    public List<Availability> availability(Collection<UUID> variantIds) {
        List<Warehouse> online = ledger.onlineWarehouses();
        return ledger.snapshots(variants.find(variantIds)).values().stream()
                .map(s -> new Availability(
                        s.variant().id(), s.trackStock(), s.allowBackorder(), s.availableOnline(online)))
                .toList();
    }

    @Override
    public List<LotResponse> lots(@Nullable UUID variantId, @Nullable Integer expiringWithinDays) {
        LocalDate before =
                expiringWithinDays == null ? null : LocalDate.now(clock).plusDays(Math.max(expiringWithinDays, 0));
        List<StockLot> found = lotRepository.search(variantId, before);
        Map<UUID, String> warehouseNames =
                warehouses.findAll().stream().collect(Collectors.toMap(Warehouse::getId, Warehouse::getName));
        Map<UUID, VariantSummary> variantMap =
                variants
                        .find(found.stream()
                                .map(StockLot::getVariantId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        return found.stream()
                .map(l -> {
                    VariantSummary v = variantMap.get(l.getVariantId());
                    return new LotResponse(
                            l.getId(),
                            l.getVariantId(),
                            v == null ? "?" : v.code(),
                            v == null ? "" : v.title(),
                            l.getWarehouseId(),
                            warehouseNames.getOrDefault(l.getWarehouseId(), "?"),
                            l.getLotCode(),
                            l.getExpiresOn(),
                            l.getQuantity());
                })
                .toList();
    }

    @Override
    public List<SerialResponse> serials(UUID variantId) {
        return serialResponses(serialRepository.findByVariantIdOrderBySerialAsc(variantId));
    }

    @Override
    public Map<UUID, List<SerialResponse>> soldSerials(String reference) {
        return serialRepository.findByReferenceAndStatusOrderBySerialAsc(reference, SerialStatus.SOLD).stream()
                .collect(Collectors.groupingBy(
                        SerialNumber::getVariantId,
                        Collectors.collectingAndThen(Collectors.toList(), this::serialResponses)));
    }

    @Override
    @Transactional
    public void swapSoldSerial(String reference, UUID variantId, String current, String replacement) {
        Map<String, SerialNumber> pieces =
                serialRepository.findByVariantIdAndSerialIn(variantId, List.of(current, replacement)).stream()
                        .collect(Collectors.toMap(SerialNumber::getSerial, Function.identity()));
        SerialNumber sold = pieces.get(current);
        SerialNumber other = pieces.get(replacement);
        if (sold == null || sold.getStatus() != SerialStatus.SOLD || !reference.equals(sold.getReference())) {
            throw new BusinessRuleException(
                    InventoryErrorCode.SERIALS_MISMATCH, "Il pezzo " + current + " non e' di " + reference);
        }
        if (other == null
                || other.getStatus() != SerialStatus.IN_STOCK
                || !other.getWarehouseId().equals(sold.getWarehouseId())) {
            throw new BusinessRuleException(
                    InventoryErrorCode.SERIALS_MISMATCH,
                    "Il pezzo " + replacement + " non e' disponibile nello stesso magazzino");
        }
        sold.restock(sold.getWarehouseId());
        other.sell(reference);
    }

    private List<SerialResponse> serialResponses(List<SerialNumber> found) {
        Map<UUID, String> warehouseNames =
                warehouses.findAll().stream().collect(Collectors.toMap(Warehouse::getId, Warehouse::getName));
        return found.stream()
                .map(s -> new SerialResponse(
                        s.getId(),
                        s.getSerial(),
                        s.getWarehouseId(),
                        warehouseNames.getOrDefault(s.getWarehouseId(), "?"),
                        s.getStatus(),
                        s.getReference()))
                .toList();
    }

    // --- supporto -----------------------------------------------------------------------------

    private Snapshot snapshot(UUID variantId) {
        List<VariantSummary> found = variants.find(List.of(variantId));
        if (found.isEmpty()) {
            throw new BusinessRuleException(InventoryErrorCode.UNKNOWN_VARIANT, "Variante inesistente");
        }
        return ledger.snapshots(found).get(variantId);
    }

    private Warehouse warehouse(UUID id) {
        return warehouses.findById(id).orElseThrow(() -> new ResourceNotFoundException("Magazzino", id));
    }

    private static int positive(int quantity) {
        if (quantity <= 0) {
            throw new BusinessRuleException(InventoryErrorCode.INVALID_MOVEMENT, "La quantita' deve essere positiva");
        }
        return quantity;
    }

    private static boolean isLow(Snapshot s, List<Warehouse> online) {
        Integer threshold = s.threshold();
        Integer available = s.availableOnline(online);
        return threshold != null && available != null && available <= threshold;
    }

    private static StockRowResponse toRow(Snapshot s, List<Warehouse> online) {
        VariantSummary v = s.variant();
        BigDecimal cost = s.item() == null ? null : s.item().getAverageCost();
        int onHand = s.onHandTotal();
        BigDecimal value = cost == null
                ? null
                : cost.multiply(BigDecimal.valueOf(Math.max(onHand, 0))).setScale(2, RoundingMode.HALF_UP);
        List<WarehouseStock> perWarehouse = new ArrayList<>();
        s.onHand()
                .forEach((warehouseId, qty) -> perWarehouse.add(
                        new WarehouseStock(warehouseId, qty, s.held().getOrDefault(warehouseId, 0))));
        return new StockRowResponse(
                v.id(),
                v.productId(),
                v.productCode(),
                v.productType(),
                v.productStatus(),
                v.code(),
                v.title(),
                v.label(),
                s.trackStock(),
                s.allowBackorder(),
                s.trackLots(),
                s.trackExpiry(),
                s.trackSerials(),
                onHand,
                s.heldTotal(),
                s.availableOnline(online),
                s.threshold(),
                isLow(s, online),
                cost,
                value,
                perWarehouse);
    }

    private List<MovementResponse> toResponses(List<StockMovement> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        Map<UUID, Warehouse> warehouseMap =
                warehouses
                        .findAllById(page.stream()
                                .map(StockMovement::getWarehouseId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(Warehouse::getId, Function.identity()));
        Map<UUID, VariantSummary> variantMap =
                variants
                        .find(page.stream()
                                .map(StockMovement::getVariantId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(VariantSummary::id, Function.identity()));
        return page.stream()
                .map(m -> {
                    VariantSummary v = variantMap.get(m.getVariantId());
                    Warehouse w = warehouseMap.get(m.getWarehouseId());
                    return new MovementResponse(
                            m.getId(),
                            m.getCreatedAt(),
                            m.getCreatedBy(),
                            m.getType(),
                            m.getWarehouseId(),
                            w == null ? "?" : w.getName(),
                            m.getVariantId(),
                            v == null ? "?" : v.code(),
                            v == null ? "" : v.title(),
                            m.getQuantity(),
                            m.getUnitCost(),
                            m.getReference(),
                            m.getNote());
                })
                .toList();
    }

    private static StockPolicyResponse toResponse(StockPolicy p) {
        return new StockPolicyResponse(
                p.getProductId(),
                p.isTrackStock(),
                p.isAllowBackorder(),
                p.isTrackLots(),
                p.isTrackExpiry(),
                p.isTrackSerials());
    }

    private static String movementName(MovementType type) {
        return switch (type) {
            case RECEIPT -> "Carico";
            case RETURN -> "Reso";
            default -> "Rettifica";
        };
    }
}
