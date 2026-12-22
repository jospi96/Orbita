package it.orbita.ecommerce.service;

import java.util.Optional;
import java.util.UUID;

/** Indirizzi pubblici del negozio, per le email e i cataloghi esterni. */
public interface ShopLinkService {

    /** Indirizzo del sito dell'insegna, senza barra finale; vuoto se non ha un dominio. */
    Optional<String> root(UUID storefrontId);

    /** Pagina del negozio, es. {@code /order/abc}; vuota se l'insegna non ha un dominio. */
    default Optional<String> page(UUID storefrontId, String path) {
        return root(storefrontId).map(root -> root + "/shop" + path);
    }
}
