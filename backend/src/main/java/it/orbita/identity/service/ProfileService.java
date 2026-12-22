package it.orbita.identity.service;

import java.util.UUID;

import it.orbita.identity.dto.ProfileCatalogResponse;
import it.orbita.identity.dto.ProfileRequest;
import it.orbita.identity.dto.ProfileResponse;

/** Profili dell'azienda corrente: quelli predefiniti si leggono, quelli personalizzati si gestiscono. */
public interface ProfileService {

    ProfileCatalogResponse catalog();

    ProfileResponse create(ProfileRequest request);

    ProfileResponse update(UUID id, ProfileRequest request);

    /** Elimina un profilo che nessun utente ha. */
    void delete(UUID id);
}
