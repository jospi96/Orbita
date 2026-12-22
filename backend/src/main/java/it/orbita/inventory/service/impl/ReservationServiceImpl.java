package it.orbita.inventory.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.StockLevelRepository;
import it.orbita.inventory.dao.StockReservationRepository;
import it.orbita.inventory.dto.ReservationAllocation;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.entity.ReservationLine;
import it.orbita.inventory.entity.StockReservation;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.InventorySettingsService;
import it.orbita.inventory.service.ReservationService;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/**
 * Prenotazioni del checkout. La merce si preleva dai magazzini online in ordine di priorita'; se
 * uno non basta si passa al successivo (spedizioni divise). Con la vendita sotto zero il resto va
 * sul primo magazzino online. Le giacenze delle varianti sono bloccate durante il calcolo.
 */
@Service
@Transactional(readOnly = true)
class ReservationServiceImpl implements ReservationService {

    private final StockReservationRepository reservations;
    private final StockLevelRepository levels;
    private final StockLedgerServiceImpl ledger;
    private final VariantLookupService variants;
    private final InventorySettingsService settings;
    private final Clock clock;

    ReservationServiceImpl(
            StockReservationRepository reservations,
            StockLevelRepository levels,
            StockLedgerServiceImpl ledger,
            VariantLookupService variants,
            InventorySettingsService settings,
            Clock clock) {
        this.reservations = reservations;
        this.levels = levels;
        this.ledger = ledger;
        this.variants = variants;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ReservationResponse reserve(ReservationRequest request) {
        Map<UUID, Integer> wanted = new LinkedHashMap<>();
        for (ReservationLineRequest line : request.lines()) {
            wanted.merge(line.variantId(), line.quantity(), Integer::sum);
        }
        Instant expiresAt =
                clock.instant().plus(Duration.ofMinutes(settings.get().reservationMinutes()));
        return toResponse(allocateAndSave(request.reference(), wanted, request.preferredWarehouseId(), expiresAt));
    }

    private StockReservation allocateAndSave(
            String reference, Map<UUID, Integer> wanted, @Nullable UUID preferredWarehouseId, Instant expiresAt) {
        levels.lockByVariantIdIn(wanted.keySet());
        List<VariantSummary> found = variants.find(wanted.keySet());
        if (found.size() != wanted.size()) {
            throw new BusinessRuleException(InventoryErrorCode.UNKNOWN_VARIANT, "Una variante del carrello non esiste");
        }
        Map<UUID, Snapshot> snapshots = ledger.snapshots(found);
        List<Warehouse> online = preferFirst(ledger.onlineWarehouses(), preferredWarehouseId);
        List<ReservationLine> lines = new ArrayList<>();
        wanted.forEach((variantId, quantity) -> lines.addAll(allocate(snapshots.get(variantId), quantity, online)));
        StockReservation saved = reservations.save(new StockReservation(reference, expiresAt, lines));
        snapshots.values().forEach(ledger::warnIfLow);
        wanted.keySet().forEach(ledger::changed);
        return saved;
    }

    private static List<Warehouse> preferFirst(List<Warehouse> online, @Nullable UUID preferredWarehouseId) {
        if (preferredWarehouseId == null) {
            return online;
        }
        List<Warehouse> ordered = new ArrayList<>(online);
        ordered.sort(Comparator.comparing(w -> !w.getId().equals(preferredWarehouseId)));
        return ordered;
    }

    @Override
    public ReservationResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional
    public ReservationResponse confirm(UUID id, String reference) {
        StockReservation reservation = find(id);
        requireActive(reservation);
        if (!reservation.isHolding(clock.instant())) {
            throw new BusinessRuleException(
                    InventoryErrorCode.RESERVATION_EXPIRED,
                    "La prenotazione e' scaduta: la merce va prenotata di nuovo");
        }
        List<ReservationLine> lines = reservation.getLines();
        Map<UUID, Snapshot> snapshots = ledger.snapshots(variants.find(
                lines.stream().map(ReservationLine::getVariantId).distinct().toList()));
        reservation.confirm();
        for (ReservationLine line : lines) {
            Snapshot snapshot = snapshots.get(line.getVariantId());
            if (line.getWarehouseId() != null && snapshot != null) {
                ledger.apply(
                        snapshot,
                        line.getWarehouseId(),
                        MovementType.SALE,
                        -line.getQuantity(),
                        snapshot.averageCost(),
                        reference,
                        null,
                        LotServiceImpl.Tracking.NONE);
            }
        }
        return toResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationResponse release(UUID id) {
        StockReservation reservation = find(id);
        requireActive(reservation);
        reservation.release();
        reservation.getLines().stream()
                .map(ReservationLine::getVariantId)
                .distinct()
                .forEach(ledger::changed);
        return toResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationResponse extend(UUID id, Instant until) {
        StockReservation reservation = find(id);
        requireActive(reservation);
        reservation.extendTo(until);
        return toResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationResponse reallocate(UUID id, @Nullable UUID preferredWarehouseId) {
        StockReservation old = find(id);
        requireActive(old);
        if (!old.isHolding(clock.instant())) {
            throw new BusinessRuleException(
                    InventoryErrorCode.RESERVATION_EXPIRED,
                    "La prenotazione e' scaduta: la merce va prenotata di nuovo");
        }
        old.release();
        reservations.saveAndFlush(old);
        Map<UUID, Integer> wanted = new LinkedHashMap<>();
        old.getLines().forEach(line -> wanted.merge(line.getVariantId(), line.getQuantity(), Integer::sum));
        return toResponse(allocateAndSave(old.getReference(), wanted, preferredWarehouseId, old.getExpiresAt()));
    }

    @Override
    @Transactional
    public void restock(
            UUID id, String reference, Map<UUID, Integer> quantities, @Nullable UUID warehouseId, String note) {
        StockReservation reservation = find(id);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new BusinessRuleException(
                    InventoryErrorCode.RESERVATION_CLOSED, "La merce di questa prenotazione non e' stata venduta");
        }
        levels.lockByVariantIdIn(quantities.keySet());
        Map<UUID, Snapshot> snapshots = ledger.snapshots(variants.find(quantities.keySet()));
        quantities.forEach((variantId, quantity) -> {
            Snapshot snapshot = snapshots.get(variantId);
            int missing = quantity;
            for (ReservationLine line : reservation.getLines()) {
                UUID target = warehouseId == null ? line.getWarehouseId() : warehouseId;
                if (snapshot == null
                        || target == null
                        || missing == 0
                        || !line.getVariantId().equals(variantId)) {
                    continue;
                }
                int back = Math.min(missing, line.getQuantity());
                ledger.apply(
                        snapshot,
                        target,
                        MovementType.RETURN,
                        back,
                        null,
                        reference,
                        note,
                        ledger.soldPieces(snapshot, reference, back));
                missing -= back;
            }
        });
    }

    private List<ReservationLine> allocate(Snapshot snapshot, int quantity, List<Warehouse> online) {
        UUID variantId = snapshot.variant().id();
        if (!snapshot.trackStock()) {
            return List.of(new ReservationLine(variantId, null, quantity));
        }
        List<ReservationLine> lines = new ArrayList<>();
        int missing = quantity;
        for (Warehouse warehouse : online) {
            int take = Math.min(Math.max(snapshot.sellable(warehouse.getId()), 0), missing);
            if (take > 0) {
                lines.add(new ReservationLine(variantId, warehouse.getId(), take));
                missing -= take;
            }
        }
        if (missing > 0) {
            if (!snapshot.allowBackorder() || online.isEmpty()) {
                int available = quantity - missing;
                throw new BusinessRuleException(
                        InventoryErrorCode.INSUFFICIENT_STOCK,
                        snapshot.variant().code() + ": disponibili " + available + " pezzi su " + quantity);
            }
            lines.add(new ReservationLine(variantId, online.getFirst().getId(), missing));
        }
        return lines;
    }

    private StockReservation find(UUID id) {
        return reservations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prenotazione", id));
    }

    private static void requireActive(StockReservation reservation) {
        if (reservation.getStatus() != ReservationStatus.ACTIVE) {
            throw new BusinessRuleException(
                    InventoryErrorCode.RESERVATION_CLOSED, "La prenotazione e' gia' confermata o rilasciata");
        }
    }

    private ReservationResponse toResponse(StockReservation r) {
        List<ReservationAllocation> allocations = r.getLines().stream()
                .map(l -> new ReservationAllocation(l.getVariantId(), l.getWarehouseId(), l.getQuantity()))
                .toList();
        int shipments = (int) allocations.stream()
                .map(ReservationAllocation::warehouseId)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        return new ReservationResponse(
                r.getId(),
                r.getReference(),
                r.getStatus(),
                r.getExpiresAt(),
                allocations,
                shipments,
                settings.get().chargeSplitShipments());
    }
}
