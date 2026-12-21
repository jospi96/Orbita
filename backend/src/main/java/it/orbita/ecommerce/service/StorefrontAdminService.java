package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.StorefrontRequest;
import it.orbita.ecommerce.dto.StorefrontResponse;

/** Insegne dell'azienda corrente con i loro domini. */
public interface StorefrontAdminService {

    List<StorefrontResponse> list();

    StorefrontResponse get(UUID id);

    StorefrontResponse create(StorefrontRequest request);

    StorefrontResponse update(UUID id, StorefrontRequest request);

    /** Collega un dominio all'insegna; un dominio appartiene a una sola insegna in tutta l'installazione. */
    StorefrontResponse addDomain(UUID id, String domain);

    StorefrontResponse removeDomain(UUID id, String domain);

    /** Carica l'immagine della home (PNG, JPEG, WebP), mostrata al posto del nome dell'insegna. */
    StorefrontResponse changeHeroImage(UUID id, @Nullable String filename, byte[] bytes);

    /** Toglie l'immagine della home: torna il nome dell'insegna. */
    StorefrontResponse removeHeroImage(UUID id);
}
