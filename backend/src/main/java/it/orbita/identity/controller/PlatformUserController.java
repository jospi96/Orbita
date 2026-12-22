package it.orbita.identity.controller;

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

import it.orbita.identity.dto.CreateSuperAdminRequest;
import it.orbita.identity.dto.PlatformUserPageResponse;
import it.orbita.identity.dto.PlatformUserResponse;
import it.orbita.identity.dto.SetPasswordRequest;
import it.orbita.identity.dto.UpdateAccountRequest;
import it.orbita.identity.service.PlatformUserService;
import it.orbita.shared.web.ApiPaths;

/** Account di tutta la piattaforma (super admin). */
@RestController
@RequestMapping(ApiPaths.PLATFORM + "/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Piattaforma - Utenti")
class PlatformUserController {

    private final PlatformUserService users;

    PlatformUserController(PlatformUserService users) {
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Cerca gli account per nome o email, con le aziende in cui lavorano")
    PlatformUserPageResponse search(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return users.search(q, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un super admin")
    PlatformUserResponse createSuperAdmin(@Valid @RequestBody CreateSuperAdminRequest request) {
        return users.createSuperAdmin(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifica i dati di un account")
    PlatformUserResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateAccountRequest request) {
        return users.update(id, request);
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reimposta la password e chiude le sessioni dell'utente")
    void setPassword(@PathVariable UUID id, @Valid @RequestBody SetPasswordRequest request) {
        users.setPassword(id, request);
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Disattiva l'account in tutte le aziende")
    PlatformUserResponse suspend(@PathVariable UUID id) {
        return users.suspend(id);
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Riattiva l'account")
    PlatformUserResponse activate(@PathVariable UUID id) {
        return users.activate(id);
    }
}
