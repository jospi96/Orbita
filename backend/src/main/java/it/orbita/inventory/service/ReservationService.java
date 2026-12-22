package it.orbita.inventory.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.ReservationResponse;

/**
 * Prenotazioni a tempo per il checkout. La merce resta bloccata per i minuti impostati
 * dall'azienda; scaduta la prenotazione torna disponibile senza bisogno di altro.
 */
public interface ReservationService {

    /**
     * Blocca la merce prelevandola dai magazzini online in ordine di priorita'.
     *
     * @throws it.orbita.shared.exception.BusinessRuleException con {@code INVENTORY_INSUFFICIENT_STOCK}
     *     se una variante non basta e non ammette la vendita sotto zero
     */
    ReservationResponse reserve(ReservationRequest request);

    ReservationResponse get(UUID id);

    /** Vende la merce prenotata: registra gli scarichi. Va fatta prima della scadenza. */
    ReservationResponse confirm(UUID id, String reference);

    /** Libera la merce, es. carrello abbandonato o pagamento fallito. */
    ReservationResponse release(UUID id);

    /**
     * Sposta la scadenza di una prenotazione attiva, es. per tenere la merce finche' arriva un
     * bonifico. Vale anche se la prenotazione e' appena scaduta, purche' non sia stata chiusa.
     */
    ReservationResponse extend(UUID id, Instant until);

    /**
     * Rifa' la ripartizione partendo dal magazzino indicato (es. il punto di ritiro), con la stessa
     * scadenza. La prenotazione vecchia si rilascia: quella restituita ha un nuovo id.
     */
    ReservationResponse reallocate(UUID id, @Nullable UUID preferredWarehouseId);

    /**
     * Rimette in magazzino merce venduta con questa prenotazione (ordine annullato o reso). Torna nei
     * magazzini da cui era partita, o in quello indicato; i pezzi con numero di serie rientrano con il loro.
     *
     * @param reference riferimento della vendita, lo stesso passato a {@link #confirm}
     * @param quantities pezzi che rientrano per variante
     * @param note motivo, scritto sui movimenti
     */
    void restock(UUID id, String reference, Map<UUID, Integer> quantities, @Nullable UUID warehouseId, String note);
}
