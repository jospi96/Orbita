package it.crm.tenant;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sedi del tenant corrente. TODO: proteggere la creazione con LOCATIONS_CONFIGURE. */
@RestController
@RequestMapping("/api/locations")
class LocationController {

    private final LocationRepository locations;

    LocationController(LocationRepository locations) {
        this.locations = locations;
    }

    record HoursDto(@NotNull DayOfWeek dayOfWeek, @NotNull LocalTime opensAt, @NotNull LocalTime closesAt) {
    }

    record LocationDto(UUID id, @NotBlank String name, String address, List<@Valid HoursDto> openingHours) {
        static LocationDto of(Location l) {
            return new LocationDto(l.getId(), l.getName(), l.getAddress(), l.getOpeningHours().stream()
                    .map(h -> new HoursDto(h.getDayOfWeek(), h.getOpensAt(), h.getClosesAt())).toList());
        }
    }

    @GetMapping
    List<LocationDto> list() {
        return locations.findAll().stream().map(LocationDto::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    LocationDto create(@Valid @RequestBody LocationDto request) {
        Location location = new Location(request.name(), request.address());
        if (request.openingHours() != null) {
            location.replaceOpeningHours(request.openingHours().stream()
                    .map(h -> new OpeningHours(h.dayOfWeek(), h.opensAt(), h.closesAt())).toList());
        }
        return LocationDto.of(locations.save(location));
    }
}
