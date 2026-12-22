package it.orbita.identity.controller;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.identity.dto.ChangePasswordRequest;
import it.orbita.identity.dto.CurrentUserResponse;
import it.orbita.identity.dto.LoginRequest;
import it.orbita.identity.dto.RefreshRequest;
import it.orbita.identity.dto.SwitchTenantRequest;
import it.orbita.identity.dto.TokenResponse;
import it.orbita.identity.service.AuthService;
import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.web.ApiPaths;

/** Accesso dello staff. Login, rinnovo e logout sono pubblici; {@code /me} richiede il token. */
@RestController
@RequestMapping(ApiPaths.AUTH)
@Tag(name = "Accesso")
class AuthController {

    private final AuthService auth;

    AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    @Operation(summary = "Login con email e password: restituisce token di accesso e refresh token")
    TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return auth.login(request, http.getRemoteAddr());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rinnova i token; il refresh token usato non vale piu'")
    TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/switch-tenant")
    @Operation(summary = "Passa a un altro salone dell'utente")
    TokenResponse switchTenant(@Valid @RequestBody SwitchTenantRequest request) {
        return auth.switchTenant(request.refreshToken(), request.tenantId());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoca il refresh token")
    void logout(@Valid @RequestBody RefreshRequest request) {
        auth.logout(request.refreshToken());
    }

    @PostMapping("/password")
    @Operation(summary = "Cambia la propria password, chiude le altre sessioni e restituisce token nuovi")
    TokenResponse changePassword(@Valid @RequestBody ChangePasswordRequest request, HttpServletRequest http) {
        return auth.changePassword(
                currentUserId(), TenantContext.current().orElse(null), request, http.getRemoteAddr());
    }

    @GetMapping("/me")
    @Operation(summary = "Utente collegato, ruoli e permessi nel salone corrente")
    CurrentUserResponse me() {
        return auth.me(currentUserId(), TenantContext.current().orElse(null));
    }

    private static UUID currentUserId() {
        return CurrentUser.id()
                .orElseThrow(() -> new OrbitaException(CommonErrorCode.AUTHENTICATION_REQUIRED, "Accesso richiesto"));
    }
}
