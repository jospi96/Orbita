package it.orbita.inventory.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import it.orbita.inventory.dto.StockValueRow;

/** Dati di magazzino per report e margini. */
public interface StockReportService {

    /** Tutte le varianti con giacenza o movimenti, in ordine di codice. */
    List<StockValueRow> stock();

    /**
     * Costo di un pezzo al momento della vendita, per riferimento (numero d'ordine) e variante. Mancano
     * le vendite registrate senza costo.
     */
    Map<String, Map<UUID, BigDecimal>> saleCosts(Collection<String> references);
}
