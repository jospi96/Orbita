package it.orbita.ecommerce.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.OrderPageResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.model.OrderStatus;

/**
 * Ordini per il back office. Per ora l'elenco, l'incasso del bonifico e l'annullo; cambi di stato,
 * spedizioni e resi arrivano con E6.
 */
public interface OrderAdminService {

    OrderPageResponse search(@Nullable OrderStatus status, @Nullable String q, int page, int size);

    OrderResponse get(UUID id);

    /** Segna come arrivato il pagamento di un ordine in attesa: la merce prenotata si scarica. */
    OrderResponse markPaid(UUID id);

    /** Annulla un ordine non ancora spedito; la merce ancora prenotata torna disponibile. */
    OrderResponse cancel(UUID id);

    /** Annulla, in tutte le aziende, gli ordini in attesa oltre la scadenza del pagamento. */
    int cancelOverdue();
}
