package it.orbita.tenant.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.UpdateLocationRequest;
import it.orbita.tenant.dto.UpdateOpeningHoursRequest;
import it.orbita.tenant.service.LocationService;

/** Sedi del tenant corrente: le gestisce chi ha LOCATIONS_CONFIGURE, come l'admin del salone. */
@RestController
@RequestMapping(ApiPaths.API_V1 + "/locations")
@Tag(name = "Sedi")
class LocationController {

    private final LocationService locations;

    LocationController(LocationService locations) {
        this.locations = locations;
    }

    @GetMapping
    @Operation(summary = "Elenca le sedi aperte; con includeInactive anche quelle chiuse")
    @PreAuthorize("!#includeInactive or hasAuthority('LOCATIONS_CONFIGURE')")
    List<LocationResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return includeInactive ? locations.findAllWithClosed() : locations.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di una sede")
    LocationResponse get(@PathVariable UUID id) {
        return locations.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una sede con i suoi orari di apertura")
    @PreAuthorize("hasAuthority('LOCATIONS_CONFIGURE')")
    LocationResponse create(@Valid @RequestBody CreateLocationRequest request) {
        return locations.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica nome e indirizzo della sede")
    @PreAuthorize("hasAuthority('LOCATIONS_CONFIGURE')")
    LocationResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateLocationRequest request) {
        return locations.update(id, request);
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Chiude la sede: non si prenota piu', ma i suoi dati restano")
    @PreAuthorize("hasAuthority('LOCATIONS_CONFIGURE')")
    LocationResponse close(@PathVariable UUID id) {
        return locations.close(id);
    }

    @PostMapping("/{id}/reopen")
    @Operation(summary = "Riapre una sede chiusa")
    @PreAuthorize("hasAuthority('LOCATIONS_CONFIGURE')")
    LocationResponse reopen(@PathVariable UUID id) {
        return locations.reopen(id);
    }

    @PutMapping("/{id}/opening-hours")
    @Operation(summary = "Sostituisce gli orari di apertura della sede")
    @PreAuthorize("hasAuthority('LOCATIONS_CONFIGURE')")
    LocationResponse updateOpeningHours(@PathVariable UUID id, @Valid @RequestBody UpdateOpeningHoursRequest request) {
        return locations.updateOpeningHours(id, request);
    }
}
