package it.orbita.identity.service;

import java.util.UUID;

import it.orbita.identity.dto.CreateSuperAdminRequest;
import it.orbita.identity.dto.PlatformUserPageResponse;
import it.orbita.identity.dto.PlatformUserResponse;
import it.orbita.identity.dto.SetPasswordRequest;
import it.orbita.identity.dto.UpdateAccountRequest;

/** Account di tutte le aziende, gestiti dal super admin. */
public interface PlatformUserService {

    PlatformUserPageResponse search(String query, int page, int size);

    PlatformUserResponse createSuperAdmin(CreateSuperAdminRequest request);

    PlatformUserResponse update(UUID id, UpdateAccountRequest request);

    /** Sceglie una password nuova e chiude le sessioni dell'utente. */
    void setPassword(UUID id, SetPasswordRequest request);

    /** Disattiva l'account in ogni azienda; nessuno puo' disattivare il proprio. */
    PlatformUserResponse suspend(UUID id);

    PlatformUserResponse activate(UUID id);
}
