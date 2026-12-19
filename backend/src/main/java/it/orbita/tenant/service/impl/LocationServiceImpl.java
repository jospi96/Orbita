package it.orbita.tenant.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.tenant.dao.LocationRepository;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.UpdateOpeningHoursRequest;
import it.orbita.tenant.entity.Location;
import it.orbita.tenant.mapper.TenantMapper;
import it.orbita.tenant.service.LocationService;

/** Sedi del salone e orari di apertura. */
@Service
@Transactional(readOnly = true)
class LocationServiceImpl implements LocationService {

    private final LocationRepository locations;
    private final TenantMapper mapper;

    LocationServiceImpl(LocationRepository locations, TenantMapper mapper) {
        this.locations = locations;
        this.mapper = mapper;
    }

    @Override
    public List<LocationResponse> findAll() {
        return mapper.toLocationResponses(locations.findAllByOrderByNameAsc());
    }

    @Override
    public LocationResponse get(UUID id) {
        return locations
                .findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Sede", id));
    }

    @Override
    @Transactional
    public LocationResponse create(CreateLocationRequest request) {
        Location location = new Location(request.name(), request.address());
        location.replaceOpeningHours(
                request.openingHoursOrEmpty().stream().map(mapper::toEntity).toList());
        return mapper.toResponse(locations.save(location));
    }

    @Override
    @Transactional
    public LocationResponse updateOpeningHours(UUID id, UpdateOpeningHoursRequest request) {
        Location location = locations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sede", id));
        location.replaceOpeningHours(
                request.openingHours().stream().map(mapper::toEntity).toList());
        return mapper.toResponse(location);
    }
}
