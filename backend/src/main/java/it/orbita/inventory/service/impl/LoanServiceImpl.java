package it.orbita.inventory.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.SerialNumberRepository;
import it.orbita.inventory.dao.StockLevelRepository;
import it.orbita.inventory.dao.StockReservationRepository;
import it.orbita.inventory.dao.SupplierItemRepository;
import it.orbita.inventory.dao.WarehouseRepository;
import it.orbita.inventory.dto.LoanRequest;
import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.dto.LoanedPiece;
import it.orbita.inventory.dto.PurchaseOrderLineRequest;
import it.orbita.inventory.dto.PurchaseOrderRequest;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.inventory.dto.SpecialOrderRequest;
import it.orbita.inventory.entity.ReservationLine;
import it.orbita.inventory.entity.SerialNumber;
import it.orbita.inventory.entity.StockReservation;
import it.orbita.inventory.entity.SupplierItem;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.model.SerialStatus;
import it.orbita.inventory.service.LoanService;
import it.orbita.inventory.service.PurchaseOrderService;
import it.orbita.inventory.service.SpecialOrderService;
import it.orbita.inventory.service.StockService;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class LoanServiceImpl implements LoanService {

    /** Una prenotazione deve avere una scadenza: questa non arriva mai. */
    private static final Duration NO_EXPIRY = Duration.ofDays(36_500);

    private static final int SEARCH_SIZE = 50;

    private final StockLedgerServiceImpl ledger;
    private final VariantLookupService variants;
    private final WarehouseRepository warehouses;
    private final StockLevelRepository levels;
    private final StockReservationRepository reservations;
    private final SerialNumberRepository serials;
    private final SupplierItemRepository supplierItems;
    private final StockService stock;
    private final PurchaseOrderService purchaseOrders;
    private final SpecialOrderService specialOrders;
    private final Clock clock;

    LoanServiceImpl(
            StockLedgerServiceImpl ledger,
            VariantLookupService variants,
            WarehouseRepository warehouses,
            StockLevelRepository levels,
            StockReservationRepository reservations,
            SerialNumberRepository serials,
            SupplierItemRepository supplierItems,
            StockService stock,
            PurchaseOrderService purchaseOrders,
            SpecialOrderService specialOrders,
            Clock clock) {
        this.ledger = ledger;
        this.variants = variants;
        this.warehouses = warehouses;
        this.levels = levels;
        this.reservations = reservations;
        this.serials = serials;
        this.supplierItems = supplierItems;
        this.stock = stock;
        this.purchaseOrders = purchaseOrders;
        this.specialOrders = specialOrders;
        this.clock = clock;
    }

    @Override
    public List<LoanStock> stock(Collection<UUID> variantIds) {
        return variantIds.isEmpty() ? List.of() : toStock(variants.find(variantIds));
    }

    @Override
    public List<LoanStock> search(@Nullable String query) {
        return toStock(variants.search(query, 0, SEARCH_SIZE).items().stream()
                .filter(variant -> variant.active() && variant.productType() == ProductType.PHYSICAL)
                .toList());
    }

    private List<LoanStock> toStock(List<VariantSummary> found) {
        Map<UUID, Snapshot> snapshots = ledger.snapshots(found);
        List<Warehouse> active = activeWarehouses();
        return found.stream()
                .map(variant -> {
                    Snapshot snapshot = snapshots.get(variant.id());
                    return new LoanStock(
                            variant.id(),
                            variant.code(),
                            name(variant),
                            variant.productType() == ProductType.PHYSICAL,
                            variant.active(),
                            snapshot.trackSerials(),
                            snapshot.trackStock() ? free(snapshot, active) : null,
                            cost(snapshot));
                })
                .toList();
    }

    private static int free(Snapshot snapshot, List<Warehouse> active) {
        return active.stream()
                .mapToInt(warehouse -> Math.max(snapshot.sellable(warehouse.getId()), 0))
                .sum();
    }

    private @Nullable BigDecimal cost(Snapshot snapshot) {
        BigDecimal average = snapshot.averageCost();
        return average != null
                ? average
                : supplierOf(snapshot.variant().id())
                        .map(SupplierItem::getPurchasePrice)
                        .orElse(null);
    }

    private Optional<SupplierItem> supplierOf(UUID variantId) {
        return supplierItems.findByVariantId(variantId).stream()
                .min(Comparator.comparing((SupplierItem item) -> !item.isPreferred())
                        .thenComparing(
                                SupplierItem::getPurchasePrice, Comparator.nullsLast(Comparator.naturalOrder())));
    }

    @Override
    public List<SerialResponse> freeSerials(UUID variantId) {
        return stock.serials(variantId).stream()
                .filter(serial -> serial.status() == SerialStatus.IN_STOCK)
                .toList();
    }

    @Override
    @Transactional
    public Optional<UUID> hold(UUID variantId, String reference) {
        levels.lockByVariantIdIn(List.of(variantId));
        Snapshot before = snapshot(variantId);
        if (!before.trackStock()) {
            return Optional.of(save(reference, new ReservationLine(variantId, null, 1)));
        }
        Optional<UUID> hold = warehouseWithPiece(before)
                .map(warehouseId -> save(reference, new ReservationLine(variantId, warehouseId, 1)));
        if (hold.isPresent()) {
            ledger.warnIfLow(before);
            ledger.changed(variantId);
        }
        return hold;
    }

    private UUID save(String reference, ReservationLine line) {
        return reservations
                .save(new StockReservation(reference, clock.instant().plus(NO_EXPIRY), List.of(line)))
                .getId();
    }

    private Optional<UUID> warehouseWithPiece(Snapshot snapshot) {
        return activeWarehouses().stream()
                .map(Warehouse::getId)
                .filter(id -> snapshot.sellable(id) > 0)
                .findFirst();
    }

    @Override
    @Transactional
    public void release(UUID holdId) {
        StockReservation hold = activeHold(holdId);
        hold.release();
        hold.getLines().forEach(line -> ledger.changed(line.getVariantId()));
    }

    private StockReservation activeHold(UUID id) {
        StockReservation hold =
                reservations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prenotazione", id));
        if (hold.getStatus() != ReservationStatus.ACTIVE) {
            throw new BusinessRuleException(
                    InventoryErrorCode.RESERVATION_CLOSED, "La prenotazione e' gia' confermata o rilasciata");
        }
        return hold;
    }

    @Override
    @Transactional
    public LoanedPiece lend(LoanRequest request) {
        UUID variantId = request.variantId();
        levels.lockByVariantIdIn(List.of(variantId));
        UUID heldIn = null;
        if (request.holdId() != null) {
            StockReservation hold = activeHold(request.holdId());
            hold.confirm();
            reservations.saveAndFlush(hold);
            heldIn = hold.getLines().getFirst().getWarehouseId();
        }
        Snapshot before = snapshot(variantId);
        if (!before.trackStock()) {
            return new LoanedPiece(variantId, null, null, request.reference());
        }
        SerialNumber serial = before.trackSerials() ? chosenSerial(before, request.serialId()) : null;
        UUID warehouseId = warehouse(before, serial, heldIn);
        if (serial != null) {
            serial.assign(request.reference());
        }
        ledger.apply(
                before,
                warehouseId,
                MovementType.ASSIGNMENT,
                -1,
                before.averageCost(),
                request.reference(),
                request.note(),
                LotServiceImpl.Tracking.NONE);
        ledger.warnIfLow(before);
        return new LoanedPiece(variantId, warehouseId, serial == null ? null : serial.getSerial(), request.reference());
    }

    private UUID warehouse(Snapshot before, @Nullable SerialNumber serial, @Nullable UUID heldIn) {
        UUID wanted = serial == null ? heldIn : serial.getWarehouseId();
        if (wanted != null && before.sellable(wanted) > 0) {
            return wanted;
        }
        if (serial != null) {
            throw insufficient(before, "i pezzi in quel magazzino sono gia' prenotati");
        }
        return warehouseWithPiece(before)
                .orElseThrow(() -> insufficient(before, "in magazzino non ci sono pezzi liberi"));
    }

    private static BusinessRuleException insufficient(Snapshot snapshot, String why) {
        return new BusinessRuleException(
                InventoryErrorCode.INSUFFICIENT_STOCK, snapshot.variant().code() + ": " + why);
    }

    private SerialNumber chosenSerial(Snapshot snapshot, @Nullable UUID serialId) {
        return Optional.ofNullable(serialId)
                .flatMap(serials::findById)
                .filter(serial ->
                        serial.getVariantId().equals(snapshot.variant().id()))
                .filter(serial -> serial.getStatus() == SerialStatus.IN_STOCK)
                .orElseThrow(() -> new BusinessRuleException(
                        InventoryErrorCode.SERIALS_MISMATCH,
                        snapshot.variant().code() + ": scegli un numero di serie presente in magazzino"));
    }

    @Override
    @Transactional
    public void takeBack(LoanedPiece piece, String note) {
        if (piece.warehouseId() == null) {
            return;
        }
        levels.lockByVariantIdIn(List.of(piece.variantId()));
        Snapshot before = snapshot(piece.variantId());
        ledger.apply(
                before,
                piece.warehouseId(),
                MovementType.ASSIGNMENT_RETURN,
                1,
                null,
                piece.reference(),
                note,
                new LotServiceImpl.Tracking(null, null, piece.serial() == null ? List.of() : List.of(piece.serial())));
    }

    @Override
    @Transactional
    public void writeOff(LoanedPiece piece) {
        if (piece.serial() != null) {
            serials.findByVariantIdAndSerialIn(piece.variantId(), List.of(piece.serial()))
                    .forEach(SerialNumber::retire);
        }
    }

    @Override
    @Transactional
    public String order(UUID variantId, String reference) {
        VariantSummary variant = snapshot(variantId).variant();
        SupplierItem item = supplierOf(variantId).orElse(null);
        Warehouse warehouse = activeWarehouses().stream().findFirst().orElse(null);
        if (item == null || warehouse == null) {
            specialOrders.request(
                    reference,
                    List.of(new SpecialOrderRequest(
                            variant.code(), name(variant), 1, item == null ? null : item.getPurchasePrice())));
            return "Da ordinare, nel riordino del magazzino";
        }
        return "Ordine "
                + purchaseOrders
                        .create(new PurchaseOrderRequest(
                                item.getSupplierId(),
                                warehouse.getId(),
                                null,
                                "Richiesta " + reference,
                                List.of(new PurchaseOrderLineRequest(variantId, 1, item.getPurchasePrice()))))
                        .number()
                + " al fornitore";
    }

    private List<Warehouse> activeWarehouses() {
        return warehouses.findAllByOrderByPriorityAscNameAsc().stream()
                .filter(Warehouse::isActive)
                .toList();
    }

    private Snapshot snapshot(UUID variantId) {
        List<VariantSummary> found = variants.find(List.of(variantId));
        if (found.isEmpty()) {
            throw new BusinessRuleException(InventoryErrorCode.UNKNOWN_VARIANT, "L'articolo non e' piu' a catalogo");
        }
        return Objects.requireNonNull(ledger.snapshots(found).get(variantId));
    }

    private static String name(VariantSummary variant) {
        return variant.label().isBlank() ? variant.title() : variant.title() + " " + variant.label();
    }
}
