package it.orbita.inventory.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.StockLevelRepository;
import it.orbita.inventory.dao.StockMovementRepository;
import it.orbita.inventory.dto.StockValueRow;
import it.orbita.inventory.entity.StockMovement;
import it.orbita.inventory.entity.Warehouse;
import it.orbita.inventory.model.MovementType;
import it.orbita.inventory.service.StockReportService;
import it.orbita.inventory.service.impl.StockLedgerServiceImpl.Snapshot;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;

@Service
@Transactional(readOnly = true)
class StockReportServiceImpl implements StockReportService {

    /** I database limitano i parametri di una query: i riferimenti si chiedono a gruppi. */
    private static final int BATCH = 500;

    private final StockLedgerServiceImpl ledger;
    private final VariantLookupService variants;
    private final StockLevelRepository levels;
    private final StockMovementRepository movements;

    StockReportServiceImpl(
            StockLedgerServiceImpl ledger,
            VariantLookupService variants,
            StockLevelRepository levels,
            StockMovementRepository movements) {
        this.ledger = ledger;
        this.variants = variants;
        this.levels = levels;
        this.movements = movements;
    }

    @Override
    public List<StockValueRow> stock() {
        List<VariantSummary> stocked = variants.find(levels.stockedVariantIds());
        Map<UUID, Snapshot> snapshots = ledger.snapshots(stocked);
        List<Warehouse> online = ledger.onlineWarehouses();
        Map<UUID, Object[]> activity =
                movements.activity().stream().collect(Collectors.toMap(row -> (UUID) row[0], Function.identity()));
        return stocked.stream()
                .map(variant -> {
                    Snapshot snapshot = snapshots.get(variant.id());
                    Object[] dates = activity.get(variant.id());
                    return new StockValueRow(
                            variant.id(),
                            variant.code(),
                            variant.title(),
                            variant.label(),
                            snapshot.onHandTotal(),
                            snapshot.availableOnline(online),
                            snapshot.threshold(),
                            snapshot.averageCost(),
                            dates == null ? null : (Instant) dates[2],
                            dates == null ? null : (Instant) dates[1]);
                })
                .toList();
    }

    @Override
    public Map<String, Map<UUID, BigDecimal>> saleCosts(Collection<String> references) {
        Map<String, Map<UUID, BigDecimal>> costs = new HashMap<>();
        List<String> all = List.copyOf(references);
        for (int start = 0; start < all.size(); start += BATCH) {
            List<String> batch = all.subList(start, Math.min(start + BATCH, all.size()));
            for (StockMovement sale : movements.findByTypeAndReferenceIn(MovementType.SALE, batch)) {
                if (sale.getUnitCost() != null) {
                    // Stesso ordine, stesso istante: tutti i movimenti della variante hanno lo stesso costo.
                    costs.computeIfAbsent(sale.getReference(), k -> new HashMap<>())
                            .put(sale.getVariantId(), sale.getUnitCost());
                }
            }
        }
        return costs;
    }
}
