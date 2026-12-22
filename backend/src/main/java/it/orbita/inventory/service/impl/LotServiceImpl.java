package it.orbita.inventory.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.SerialNumberRepository;
import it.orbita.inventory.dao.StockLotRepository;
import it.orbita.inventory.entity.SerialNumber;
import it.orbita.inventory.entity.StockLot;
import it.orbita.inventory.exception.InventoryErrorCode;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.model.SerialStatus;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.shared.exception.BusinessRuleException;

/**
 * Lotti, scadenze e numeri di serie, per i prodotti che li seguono. Le uscite prelevano dal lotto
 * che scade prima (FEFO) e i numeri di serie dal pezzo entrato per primo. La merce scaduta non si
 * vende: resta in magazzino finche' non la si toglie con una rettifica, che la preleva per prima.
 */
@Service
@Transactional
class LotServiceImpl {

    /** Lotto prelevato: serve per rimetterlo uguale in un altro magazzino. */
    record Taken(String lotCode, @Nullable LocalDate expiresOn, int quantity) {}

    /** Dati di tracciabilita' di un'entrata. */
    record Tracking(@Nullable String lotCode, @Nullable LocalDate expiresOn, List<String> serials) {

        static final Tracking NONE = new Tracking(null, null, List.of());
    }

    /** Lotto usato quando la merce rientra senza un lotto indicato (reso o rettifica). */
    static final String NO_LOT = "SENZA-LOTTO";

    private final StockLotRepository lots;
    private final SerialNumberRepository serials;
    private final Clock clock;

    LotServiceImpl(StockLotRepository lots, SerialNumberRepository serials, Clock clock) {
        this.lots = lots;
        this.serials = serials;
        this.clock = clock;
    }

    /** Pezzi scaduti per variante e magazzino. */
    Map<UUID, Map<UUID, Integer>> expired(Collection<UUID> variantIds) {
        Map<UUID, Map<UUID, Integer>> result = new HashMap<>();
        if (!variantIds.isEmpty()) {
            for (Object[] row : lots.expiredQuantities(variantIds, LocalDate.now(clock))) {
                result.computeIfAbsent((UUID) row[1], k -> new HashMap<>())
                        .put((UUID) row[0], ((Number) row[2]).intValue());
            }
        }
        return result;
    }

    Tracking soldPieces(UUID variantId, String reference, int quantity) {
        List<String> sold = serials.findByReferenceAndStatusOrderBySerialAsc(reference, SerialStatus.SOLD).stream()
                .filter(serial -> serial.getVariantId().equals(variantId))
                .limit(quantity)
                .map(SerialNumber::getSerial)
                .toList();
        return new Tracking(null, null, sold);
    }

    /** Merce che entra: carico, reso o rettifica in aumento. */
    void in(Snapshot snapshot, UUID warehouseId, MovementType type, int quantity, Tracking tracking) {
        UUID variantId = snapshot.variant().id();
        if (snapshot.trackLots()) {
            String lotCode = tracking.lotCode();
            if (lotCode == null && type == MovementType.RECEIPT) {
                throw new BusinessRuleException(
                        InventoryErrorCode.LOT_REQUIRED, snapshot.variant().code() + ": indica il lotto del carico");
            }
            if (snapshot.trackExpiry() && type == MovementType.RECEIPT && tracking.expiresOn() == null) {
                throw new BusinessRuleException(
                        InventoryErrorCode.LOT_REQUIRED, snapshot.variant().code() + ": indica la scadenza del lotto");
            }
            addToLot(warehouseId, variantId, lotCode == null ? NO_LOT : lotCode, tracking.expiresOn(), quantity);
        }
        if (snapshot.trackSerials()) {
            registerSerials(snapshot, warehouseId, type, quantity, tracking.serials());
        }
    }

    /** Merce che esce (vendita o rettifica in calo): lotti FEFO e numeri di serie piu' vecchi. */
    List<Taken> out(Snapshot snapshot, UUID warehouseId, MovementType type, int quantity, @Nullable String reference) {
        LocalDate today = LocalDate.now(clock);
        UUID variantId = snapshot.variant().id();
        List<Taken> taken = new ArrayList<>();
        if (snapshot.trackLots()) {
            int missing = quantity;
            for (StockLot lot : lots.available(warehouseId, variantId)) {
                if (missing == 0) {
                    break;
                }
                if (type == MovementType.SALE && lot.isExpired(today)) {
                    continue;
                }
                int take = Math.min(lot.getQuantity(), missing);
                lot.add(-take);
                missing -= take;
                taken.add(new Taken(lot.getLotCode(), lot.getExpiresOn(), take));
            }
        }
        // Nella consegna a una persona il pezzo lo sceglie chi consegna.
        if (snapshot.trackSerials() && type != MovementType.ASSIGNMENT) {
            serials
                    .findByVariantIdAndWarehouseIdAndStatusOrderByCreatedAtAsc(
                            variantId, warehouseId, SerialStatus.IN_STOCK)
                    .stream()
                    .limit(quantity)
                    .forEach(serial -> serial.sell(reference));
        }
        return taken;
    }

    /** Trasferimento: gli stessi lotti e numeri di serie passano all'altro magazzino. */
    void move(Snapshot snapshot, UUID from, UUID to, int quantity) {
        UUID variantId = snapshot.variant().id();
        if (snapshot.trackLots()) {
            int missing = quantity;
            for (StockLot lot : lots.available(from, variantId)) {
                if (missing == 0) {
                    break;
                }
                int take = Math.min(lot.getQuantity(), missing);
                lot.add(-take);
                missing -= take;
                addToLot(to, variantId, lot.getLotCode(), lot.getExpiresOn(), take);
            }
        }
        if (snapshot.trackSerials()) {
            serials
                    .findByVariantIdAndWarehouseIdAndStatusOrderByCreatedAtAsc(variantId, from, SerialStatus.IN_STOCK)
                    .stream()
                    .limit(quantity)
                    .forEach(serial -> serial.moveTo(to));
        }
    }

    private void addToLot(
            UUID warehouseId, UUID variantId, String lotCode, @Nullable LocalDate expiresOn, int quantity) {
        StockLot lot = lots.findByWarehouseIdAndVariantIdAndLotCode(warehouseId, variantId, lotCode)
                .orElseGet(() -> new StockLot(warehouseId, variantId, lotCode, expiresOn));
        lot.expiresOn(expiresOn);
        lot.add(quantity);
        lots.save(lot);
    }

    private void registerSerials(
            Snapshot snapshot, UUID warehouseId, MovementType type, int quantity, List<String> given) {
        UUID variantId = snapshot.variant().id();
        List<String> cleaned = given.stream().map(String::strip).toList();
        if (type == MovementType.RECEIPT && cleaned.size() != quantity) {
            throw new BusinessRuleException(
                    InventoryErrorCode.SERIALS_MISMATCH,
                    snapshot.variant().code() + ": servono " + quantity + " numeri di serie, ne hai indicati "
                            + cleaned.size());
        }
        if (new HashSet<>(cleaned).size() != cleaned.size()) {
            throw new BusinessRuleException(InventoryErrorCode.DUPLICATE_SERIAL, "Numeri di serie ripetuti");
        }
        List<SerialNumber> existing =
                cleaned.isEmpty() ? List.of() : serials.findByVariantIdAndSerialIn(variantId, cleaned);
        if (type == MovementType.RETURN || type == MovementType.ASSIGNMENT_RETURN) {
            // Un pezzo reso o restituito torna in magazzino con il suo numero di serie.
            existing.forEach(serial -> serial.restock(warehouseId));
            return;
        }
        if (!existing.isEmpty()) {
            throw new BusinessRuleException(
                    InventoryErrorCode.DUPLICATE_SERIAL,
                    "Numero di serie gia' registrato: " + existing.getFirst().getSerial());
        }
        cleaned.forEach(serial -> serials.save(new SerialNumber(variantId, warehouseId, serial)));
    }
}
