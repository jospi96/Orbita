package it.orbita.tenant.service;

import java.util.List;
import java.util.UUID;

import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.UpdateOpeningHoursRequest;

/** Sedi del tenant corrente. */
public interface LocationService {

    List<LocationResponse> findAll();

    LocationResponse get(UUID id);

    LocationResponse create(CreateLocationRequest request);

    LocationResponse updateOpeningHours(UUID id, UpdateOpeningHoursRequest request);
}
