package it.orbita.tenant.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.tenant.dao.LocationRepository;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.OpeningHoursDto;
import it.orbita.tenant.dto.UpdateLocationRequest;
import it.orbita.tenant.dto.UpdateOpeningHoursRequest;
import it.orbita.tenant.entity.Location;
import it.orbita.tenant.mapper.TenantMapper;
import it.orbita.tenant.service.LocationService;
import it.orbita.tenant.service.LocationUsage;

/** Sedi del salone e orari di apertura. */
@Service
@Transactional(readOnly = true)
class LocationServiceImpl implements LocationService {

    private final LocationRepository locations;
    private final TenantMapper mapper;
    private final List<LocationUsage> usages;
    private final ActivityLog activity;

    LocationServiceImpl(
            LocationRepository locations, TenantMapper mapper, List<LocationUsage> usages, ActivityLog activity) {
        this.locations = locations;
        this.mapper = mapper;
        this.usages = usages;
        this.activity = activity;
    }

    @Override
    public List<LocationResponse> findAll() {
        return mapper.toLocationResponses(locations.findByActiveTrueOrderByNameAsc());
    }

    @Override
    public List<LocationResponse> findAllWithClosed() {
        return mapper.toLocationResponses(locations.findAllByOrderByNameAsc());
    }

    @Override
    public LocationResponse get(UUID id) {
        return mapper.toResponse(find(id));
    }

    @Override
    @Transactional
    public LocationResponse create(CreateLocationRequest request) {
        requireNoOverlap(request.openingHoursOrEmpty());
        Location location = new Location(request.name(), request.address());
        location.replaceOpeningHours(
                request.openingHoursOrEmpty().stream().map(mapper::toEntity).toList());
        Location saved = locations.save(location);
        activity.record("LOCATION_CREATED", "Sede %s creata".formatted(saved.getName()));
        return mapper.toResponse(saved);
    }

    @Override
    @Transactional
    public LocationResponse update(UUID id, UpdateLocationRequest request) {
        Location location = find(id);
        location.rename(request.name(), request.address());
        activity.record("LOCATION_UPDATED", "Sede %s modificata".formatted(location.getName()));
        return mapper.toResponse(location);
    }

    @Override
    @Transactional
    public LocationResponse close(UUID id) {
        Location location = find(id);
        usages.forEach(usage -> usage.requireClosable(id));
        location.close();
        activity.record("LOCATION_CLOSED", "Sede %s chiusa".formatted(location.getName()));
        return mapper.toResponse(location);
    }

    @Override
    @Transactional
    public LocationResponse reopen(UUID id) {
        Location location = find(id);
        location.reopen();
        activity.record("LOCATION_REOPENED", "Sede %s riaperta".formatted(location.getName()));
        return mapper.toResponse(location);
    }

    @Override
    @Transactional
    public LocationResponse updateOpeningHours(UUID id, UpdateOpeningHoursRequest request) {
        requireNoOverlap(request.openingHours());
        Location location = find(id);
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

    private Location find(UUID id) {
        return locations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sede", id));
    }
}
