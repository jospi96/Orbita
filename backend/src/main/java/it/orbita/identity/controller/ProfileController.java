package it.orbita.identity.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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

import it.orbita.identity.dto.ProfileCatalogResponse;
import it.orbita.identity.dto.ProfileRequest;
import it.orbita.identity.dto.ProfileResponse;
import it.orbita.identity.service.ProfileService;
import it.orbita.shared.web.ApiPaths;

/** Profili di accesso dell'azienda corrente. */
@RestController
@RequestMapping(ApiPaths.API_V1 + "/profiles")
@PreAuthorize("hasAuthority('USERS_MANAGE')")
@Tag(name = "Profili di accesso")
class ProfileController {

    private final ProfileService profiles;

    ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    @Operation(summary = "Profili predefiniti e personalizzati, con i permessi disponibili")
    ProfileCatalogResponse catalog() {
        return profiles.catalog();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un profilo personalizzato")
    ProfileResponse create(@Valid @RequestBody ProfileRequest request) {
        return profiles.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica un profilo personalizzato")
    ProfileResponse update(@PathVariable UUID id, @Valid @RequestBody ProfileRequest request) {
        return profiles.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un profilo che nessun utente ha")
    void delete(@PathVariable UUID id) {
        profiles.delete(id);
    }
}
