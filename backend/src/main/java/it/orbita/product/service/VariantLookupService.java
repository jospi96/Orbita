package it.orbita.product.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.VariantPageResponse;
import it.orbita.product.dto.VariantSummary;

/** Ricerca delle varianti per gli altri moduli, senza passare dalla scheda prodotto. */
public interface VariantLookupService {

    /** Varianti il cui codice, o il codice o titolo del prodotto, contiene il testo; {@code page} parte da 0. */
    VariantPageResponse search(@Nullable String query, int page, int size);

    /** Le varianti richieste che esistono, nell'ordine dei codici. */
    List<VariantSummary> find(Collection<UUID> variantIds);
}
