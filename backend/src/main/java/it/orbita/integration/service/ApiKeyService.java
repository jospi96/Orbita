package it.orbita.integration.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import it.orbita.integration.dto.ApiAccess;
import it.orbita.integration.dto.ApiKeyCreatedResponse;
import it.orbita.integration.dto.ApiKeyRequest;
import it.orbita.integration.dto.ApiKeyResponse;

/** Chiavi dell'API pubblica. */
public interface ApiKeyService {

    List<ApiKeyResponse> list();

    ApiKeyCreatedResponse create(ApiKeyRequest request);

    /** La chiave smette subito di funzionare e resta nell'elenco. */
    ApiKeyResponse revoke(UUID id);

    /**
     * Riconosce la chiave di una chiamata, in tutte le aziende; vuoto se non esiste, e' scaduta o revocata.
     *
     * @throws it.orbita.shared.exception.OrbitaException se la chiave e' buona ma l'azienda e' sospesa,
     *     non ha l'e-commerce o ha l'API spenta
     */
    Optional<ApiAccess> authenticate(String secret);
}
