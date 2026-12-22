package it.orbita.tenant.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.tenant.dao.LocationRepository;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.OpeningHoursDto;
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
        requireNoOverlap(request.openingHoursOrEmpty());
        Location location = new Location(request.name(), request.address());
        location.replaceOpeningHours(
                request.openingHoursOrEmpty().stream().map(mapper::toEntity).toList());
        return mapper.toResponse(locations.save(location));
    }

    @Override
    @Transactional
    public LocationResponse updateOpeningHours(UUID id, UpdateOpeningHoursRequest request) {
        requireNoOverlap(request.openingHours());
        Location location = locations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sede", id));
        location.replaceOpeningHours(
                request.openingHours().stream().map(mapper::toEntity).toList());
        return mapper.toResponse(location);
    }

    private static void requireNoOverlap(List<OpeningHoursDto> hours) {
        List<OpeningHoursDto> sorted = hours.stream()
                .sorted(Comparator.comparing(OpeningHoursDto::dayOfWeek).thenComparing(OpeningHoursDto::opensAt))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            OpeningHoursDto previous = sorted.get(i - 1);
            OpeningHoursDto current = sorted.get(i);
            if (previous.dayOfWeek() == current.dayOfWeek() && current.opensAt().isBefore(previous.closesAt())) {
                throw new BusinessRuleException("Nello stesso giorno ci sono fasce di apertura sovrapposte");
            }
        }
    }
}
