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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.tenant.dto.CreateLocationRequest;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.dto.UpdateOpeningHoursRequest;
import it.orbita.tenant.service.LocationService;

/** Sedi del tenant corrente. Fase 2: creazione protetta da LOCATIONS_CONFIGURE. */
@RestController
@RequestMapping(ApiPaths.API_V1 + "/locations")
@Tag(name = "Sedi")
class LocationController {

    private final LocationService locations;

    LocationController(LocationService locations) {
        this.locations = locations;
    }

    @GetMapping
    @Operation(summary = "Elenca le sedi del tenant")
    List<LocationResponse> list() {
        return locations.findAll();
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

    @PutMapping("/{id}/opening-hours")
    @Operation(summary = "Sostituisce gli orari di apertura della sede")
    @PreAuthorize("hasAuthority('LOCATIONS_CONFIGURE')")
    LocationResponse updateOpeningHours(@PathVariable UUID id, @Valid @RequestBody UpdateOpeningHoursRequest request) {
        return locations.updateOpeningHours(id, request);
    }
}
