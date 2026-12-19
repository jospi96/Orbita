package it.orbita.identity.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.service.UserService;
import it.orbita.shared.web.ApiPaths;

/** Il super admin aggiunge lo staff a un salone, per esempio il primo amministratore. */
@RestController
@RequestMapping(ApiPaths.PLATFORM + "/tenants/{tenantId}/members")
@Tag(name = "Piattaforma - Tenant")
class PlatformMemberController {

    private final UserService users;

    PlatformMemberController(UserService users) {
        this.users = users;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un membro al salone indicato")
    MemberResponse add(@PathVariable UUID tenantId, @Valid @RequestBody CreateUserRequest request) {
        return users.addMemberToTenant(tenantId, request);
    }
}
