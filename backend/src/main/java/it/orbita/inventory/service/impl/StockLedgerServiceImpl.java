package it.orbita.inventory.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.InventoryItemRepository;
import it.orbita.inventory.dao.StockLevelRepository;
import it.orbita.inventory.dao.StockMovementRepository;
import it.orbita.inventory.dao.StockPolicyRepository;
import it.orbita.inventory.dao.StockReservationRepository;
import it.orbita.inventory.dao.WarehouseRepository;
import it.orbita.inventory.entity.InventoryItem;
import it.orbita.inventory.entity.StockLevel;
import it.orbita.inventory.entity.StockMovement;
import it.orbita.inventory.entity.StockPolicy;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.event.StockChanged;
import it.orbita.inventory.event.StockLow;
import it.orbita.inventory.model.MovementType;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.model.ProductType;
import it.orbita.shared.tenancy.TenantContext;

/**
 * Registro di magazzino usato dagli altri servizi del modulo: fotografa la giacenza delle varianti
 * e registra i movimenti, aggiornando giacenza, costo medio e avviso di sotto scorta.
 */
@Service
@Transactional(readOnly = true)
class StockLedgerServiceImpl {

    /** Giacenza di una variante in un istante, magazzino per magazzino. */
    record Snapshot(
            VariantSummary variant,
            boolean trackStock,
            boolean allowBackorder,
            boolean trackLots,
            boolean trackExpiry,
            boolean trackSerials,
            Map<UUID, Integer> onHand,
            Map<UUID, Integer> held,
            Map<UUID, Integer> expired,
            @Nullable InventoryItem item) {

        int onHandTotal() {
            return onHand.values().stream().mapToInt(Integer::intValue).sum();
        }

        int heldTotal() {
            return held.values().stream().mapToInt(Integer::intValue).sum();
        }

        int free(UUID warehouseId) {
            return onHand.getOrDefault(warehouseId, 0) - held.getOrDefault(warehouseId, 0);
        }

        /** Pezzi liberi che si possono vendere: quelli scaduti restano fuori. */
        int sellable(UUID warehouseId) {
            return free(warehouseId) - expired.getOrDefault(warehouseId, 0);
        }

        /** Pezzi vendibili nei magazzini online; nullo se la giacenza non e' seguita. */
        @Nullable
        Integer availableOnline(Collection<Warehouse> online) {
            if (!trackStock) {
                return null;
            }
            return online.stream().mapToInt(w -> sellable(w.getId())).sum();
        }

        @Nullable
        Integer threshold() {
            return item == null ? null : item.getReorderThreshold();
        }

        /** Costo medio ponderato di un pezzo, se si conosce. */
        @Nullable
        BigDecimal averageCost() {
            return item == null ? null : item.getAverageCost();
        }
    }

    private final StockLevelRepository levels;
    private final StockMovementRepository movements;
    private final InventoryItemRepository items;
    private final StockPolicyRepository policies;
    private final StockReservationRepository reservations;
    private final WarehouseRepository warehouses;
    private final LotServiceImpl lotService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    StockLedgerServiceImpl(
            StockLevelRepository levels,
            StockMovementRepository movements,
            InventoryItemRepository items,
            StockPolicyRepository policies,
            StockReservationRepository reservations,
            WarehouseRepository warehouses,
            LotServiceImpl lotService,
            ApplicationEventPublisher events,
            Clock clock) {
        this.levels = levels;
        this.movements = movements;
        this.items = items;
        this.policies = policies;
        this.reservations = reservations;
        this.warehouses = warehouses;
        this.lotService = lotService;
        this.events = events;
        this.clock = clock;
    }

    /** Magazzini attivi con vendita online, in ordine di priorita'. */
    List<Warehouse> onlineWarehouses() {
        return warehouses.findAllByOrderByPriorityAscNameAsc().stream()
                .filter(Warehouse::isOnline)
                .toList();
    }

    Map<UUID, Snapshot> snapshots(List<VariantSummary> variants) {
        if (variants.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = variants.stream().map(VariantSummary::id).toList();
        Map<UUID, Map<UUID, Integer>> onHand = new HashMap<>();
        levels.findByVariantIdIn(ids)
                .forEach(level -> onHand.computeIfAbsent(level.getVariantId(), k -> new HashMap<>())
                        .put(level.getWarehouseId(), level.getOnHand()));
        Map<UUID, Map<UUID, Integer>> held = new HashMap<>();
        for (Object[] row : reservations.heldQuantities(ids, clock.instant())) {
            held.computeIfAbsent((UUID) row[1], k -> new HashMap<>()).put((UUID) row[0], ((Number) row[2]).intValue());
        }
        Map<UUID, InventoryItem> itemMap = items.findByVariantIdIn(ids).stream()
                .collect(Collectors.toMap(InventoryItem::getVariantId, Function.identity()));
        Map<UUID, StockPolicy> policyMap = policies
                .findByProductIdIn(
                        variants.stream().map(VariantSummary::productId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(StockPolicy::getProductId, Function.identity()));
        Map<UUID, Map<UUID, Integer>> expired =
                lotService.expired(policyMap.values().stream().anyMatch(StockPolicy::isTrackLots) ? ids : List.of());
        Map<UUID, Snapshot> result = new HashMap<>();
        for (VariantSummary variant : variants) {
            StockPolicy policy = policyMap.get(variant.productId());
            boolean track = policy == null ? variant.productType() == ProductType.PHYSICAL : policy.isTrackStock();
            boolean backorder = policy != null && policy.isAllowBackorder();
            result.put(
                    variant.id(),
                    new Snapshot(
                            variant,
                            track,
                            backorder,
                            policy != null && policy.isTrackLots(),
                            policy != null && policy.isTrackExpiry(),
                            policy != null && policy.isTrackSerials(),
                            onHand.getOrDefault(variant.id(), Map.of()),
                            held.getOrDefault(variant.id(), Map.of()),
                            policy != null && policy.isTrackLots()
                                    ? expired.getOrDefault(variant.id(), Map.of())
                                    : Map.of(),
                            itemMap.get(variant.id())));
        }
        return result;
    }

    /** I numeri di serie con cui i pezzi venduti rientrano; vuoto se il prodotto non li segue. */
    LotServiceImpl.Tracking soldPieces(Snapshot snapshot, String reference, int quantity) {
        return snapshot.trackSerials()
                ? lotService.soldPieces(snapshot.variant().id(), reference, quantity)
                : LotServiceImpl.Tracking.NONE;
    }

    /** Registra un movimento e aggiorna giacenza e costo medio. Poi va chiamato {@link #warnIfLow}. */
    @Transactional
    StockMovement apply(
            Snapshot before,
            UUID warehouseId,
            MovementType type,
            int delta,
            @Nullable BigDecimal unitCost,
            @Nullable String reference,
            @Nullable String note,
            LotServiceImpl.Tracking tracking) {
        UUID variantId = before.variant().id();
        if (type != MovementType.TRANSFER_IN && type != MovementType.TRANSFER_OUT) {
            if (delta > 0) {
                lotService.in(before, warehouseId, type, delta, tracking);
            } else if (delta < 0) {
                lotService.out(before, warehouseId, type, -delta, reference);
            }
        }
        if (type == MovementType.RECEIPT && unitCost != null && delta > 0) {
            InventoryItem item = items.findByVariantId(variantId).orElseGet(() -> new InventoryItem(variantId));
            item.receive(levels.totalOnHand(variantId), delta, unitCost);
            items.save(item);
        }
        StockLevel level = levels.findByWarehouseIdAndVariantId(warehouseId, variantId)
                .orElseGet(() -> new StockLevel(warehouseId, variantId));
        level.add(delta);
        levels.save(level);
        StockMovement movement =
                movements.save(new StockMovement(warehouseId, variantId, type, delta, unitCost, reference, note));
        if (type != MovementType.TRANSFER_OUT) {
            // Un trasferimento sono due movimenti: basta avvisare una volta.
            changed(variantId);
        }
        return movement;
    }

    /** Avvisa gli altri moduli che la merce libera di una variante e' cambiata. */
    void changed(UUID variantId) {
        events.publishEvent(new StockChanged(TenantContext.require(), variantId));
    }

    /**
     * Confronta la disponibilita' online di prima con quella attuale e pubblica {@link StockLow}
     * quando scende alla soglia di riordino. Da chiamare dopo ogni cambiamento (movimento o prenotazione).
     */
    @Transactional
    void warnIfLow(Snapshot before) {
        Integer threshold = before.threshold();
        if (threshold == null || !before.trackStock()) {
            return;
        }
        List<Warehouse> online = onlineWarehouses();
        Integer availableBefore = before.availableOnline(online);
        Integer availableAfter =
                snapshots(List.of(before.variant())).get(before.variant().id()).availableOnline(online);
        if (availableBefore != null
                && availableAfter != null
                && availableBefore > threshold
                && availableAfter <= threshold) {
            events.publishEvent(
                    new StockLow(TenantContext.require(), before.variant().id(), availableAfter, threshold));
        }
    }
}
