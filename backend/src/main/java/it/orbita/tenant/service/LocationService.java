package it.orbita.tenant.service;

import java.util.List;
import java.util.UUID;

import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.UpdateLocationRequest;
import it.orbita.tenant.dto.UpdateOpeningHoursRequest;

/** Sedi del tenant corrente. */
public interface LocationService {

    /** Le sedi aperte. */
    List<LocationResponse> findAll();

    /** Anche le sedi chiuse, per la schermata di gestione. */
    List<LocationResponse> findAllWithClosed();

    LocationResponse get(UUID id);

    LocationResponse create(CreateLocationRequest request);

    LocationResponse update(UUID id, UpdateLocationRequest request);

    /** Chiude la sede; rifiutato se un modulo ha ancora impegni li', come appuntamenti futuri. */
    LocationResponse close(UUID id);

    LocationResponse reopen(UUID id);

    LocationResponse updateOpeningHours(UUID id, UpdateOpeningHoursRequest request);
}
