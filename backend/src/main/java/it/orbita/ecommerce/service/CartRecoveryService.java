package it.orbita.ecommerce.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import it.orbita.ecommerce.dto.AbandonedCart;

/**
 * Carrelli abbandonati per il modulo marketing. Compaiono solo quelli di chi si puo' avvisare: clienti
 * con un account verificato od ospiti che al checkout hanno accettato il promemoria.
 */
public interface CartRecoveryService {

    /** Carrelli pieni dell'azienda modificati l'ultima volta nel periodo, dal piu' vecchio. */
    List<UUID> idle(Instant from, Instant to, int max);

    /** Il carrello, vuoto se nel frattempo e' stato comprato, svuotato o non si puo' piu' avvisare. */
    Optional<AbandonedCart> find(UUID cartId);

    /** Totale in euro di un ordine, per misurare i carrelli recuperati. */
    BigDecimal orderTotal(UUID orderId);
}
