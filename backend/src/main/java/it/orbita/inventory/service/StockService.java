package it.orbita.inventory.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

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

/** Giacenze, movimenti e regole di magazzino dell'azienda corrente. */
public interface StockService {

    /** Situazione per variante, con la ricerca del catalogo; {@code page} parte da 0. */
    StockPageResponse overview(@Nullable String query, int page, int size);

    /** Situazione di una sola variante. */
    StockRowResponse row(UUID variantId);

    InventorySummaryResponse summary();

    /** Costo medio ponderato in euro delle varianti che ne hanno uno. */
    Map<UUID, BigDecimal> averageCosts(Collection<UUID> variantIds);

    MovementPageResponse movements(@Nullable UUID variantId, @Nullable UUID warehouseId, int page, int size);

    /** Carico, reso o rettifica inventariale. */
    MovementResponse record(MovementRequest request);

    /** Trasferimento tra magazzini: uscita ed entrata collegate. */
    List<MovementResponse> transfer(TransferRequest request);

    /** Regole valide per tutte le varianti del prodotto (giacenza seguita, vendita sotto zero). */
    StockPolicyResponse updatePolicy(UUID productId, StockPolicyRequest request);

    StockRowResponse updateThreshold(UUID variantId, ThresholdRequest request);

    /** Lotti con merce; {@code expiringWithinDays} limita a quelli che scadono entro tanti giorni. */
    List<LotResponse> lots(@Nullable UUID variantId, @Nullable Integer expiringWithinDays);

    List<SerialResponse> serials(UUID variantId);

    /** Numeri di serie usciti con un riferimento di vendita (numero d'ordine), per variante. */
    Map<UUID, List<SerialResponse>> soldSerials(String reference);

    /**
     * Cambia il pezzo consegnato: chi prepara l'ordine sceglie un altro numero di serie dello stesso
     * magazzino, e quello assegnato in automatico torna disponibile.
     */
    void swapSoldSerial(String reference, UUID variantId, String current, String replacement);

    /** Disponibilita' online delle varianti richieste (le sconosciute vengono ignorate). */
    List<Availability> availability(Collection<UUID> variantIds);
}
