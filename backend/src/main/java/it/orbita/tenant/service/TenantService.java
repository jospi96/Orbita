package it.orbita.tenant.service;

import java.util.List;
import java.util.UUID;

import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.TenantResponse;

/** Gestione dei tenant della piattaforma (Super Admin). */
public interface TenantService {

    /** Crea il tenant e pubblica {@link it.orbita.tenant.event.TenantCreated}. */
    TenantResponse create(CreateTenantRequest request);

    List<TenantResponse> findAll();

    TenantResponse get(UUID id);

    boolean exists();
}
