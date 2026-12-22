package it.orbita.marketplace.service;

import java.util.Optional;

/** Cataloghi letti dai canali. */
public interface MarketplaceFeedService {

    /** Il catalogo all'indirizzo segreto, vuoto se non esiste o se il canale e' spento. */
    Optional<String> feed(String token);
}
