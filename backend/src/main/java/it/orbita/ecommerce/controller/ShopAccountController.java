package it.orbita.ecommerce.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.dto.ShopAccountLoginRequest;
import it.orbita.ecommerce.dto.ShopAccountRegisterRequest;
import it.orbita.ecommerce.dto.ShopAccountResponse;
import it.orbita.ecommerce.dto.ShopAccountSessionResponse;
import it.orbita.ecommerce.dto.ShopAccountUpdateRequest;
import it.orbita.ecommerce.dto.ShopEmailVerificationRequest;
import it.orbita.ecommerce.dto.ShopGoogleLoginRequest;
import it.orbita.ecommerce.dto.ShopPasswordChangeRequest;
import it.orbita.ecommerce.dto.ShopPasswordResetRequest;
import it.orbita.ecommerce.service.ShopAccountService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.shared.web.ApiPaths;

/** Account del cliente nel negozio. Chi e' entrato manda il suo segreto nell'header {@code X-Shop-Account}. */
@RestController
@RequestMapping(ApiPaths.SHOP + "/account")
@Tag(name = "Negozio online - Account")
class ShopAccountController {

    static final String HEADER = "X-Shop-Account";

    private final ShopAccountService accounts;

    ShopAccountController(ShopAccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un account; il carrello dell'ospite passa all'account")
    ShopAccountSessionResponse register(
            HttpServletRequest request, @Valid @RequestBody ShopAccountRegisterRequest body) {
        return accounts.register(TenantFilter.shopDomain(request), body, request.getRemoteAddr());
    }

    @PostMapping("/login")
    @Operation(summary = "Accede con email e password e unisce il carrello")
    ShopAccountSessionResponse login(HttpServletRequest request, @Valid @RequestBody ShopAccountLoginRequest body) {
        return accounts.login(TenantFilter.shopDomain(request), body, request.getRemoteAddr());
    }

    @PostMapping("/google")
    @Operation(summary = "Accede con Google; al primo accesso crea l'account")
    ShopAccountSessionResponse google(HttpServletRequest request, @Valid @RequestBody ShopGoogleLoginRequest body) {
        return accounts.google(TenantFilter.shopDomain(request), body);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Chiude la sessione")
    void logout(@RequestHeader(name = HEADER, required = false) @Nullable String session) {
        accounts.logout(session);
    }

    @GetMapping
    @Operation(summary = "Dati dell'account")
    ShopAccountResponse me(@RequestHeader(name = HEADER, required = false) @Nullable String session) {
        return accounts.me(session);
    }

    @PutMapping
    @Operation(summary = "Cambia nome, cognome e telefono")
    ShopAccountResponse update(
            @RequestHeader(name = HEADER, required = false) @Nullable String session,
            @Valid @RequestBody ShopAccountUpdateRequest body) {
        return accounts.update(session, body);
    }

    @GetMapping("/orders")
    @Operation(summary = "Ordini dell'account, dal piu' recente")
    List<AccountOrderResponse> orders(@RequestHeader(name = HEADER, required = false) @Nullable String session) {
        return accounts.orders(session);
    }

    @PostMapping("/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda di nuovo l'email di verifica")
    void sendVerification(
            HttpServletRequest request, @RequestHeader(name = HEADER, required = false) @Nullable String session) {
        accounts.sendVerification(TenantFilter.shopDomain(request), session);
    }

    @PostMapping("/verification/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Verifica l'email con il segreto ricevuto")
    void verify(@Valid @RequestBody ShopEmailVerificationRequest body) {
        accounts.verifyEmail(body.token());
    }

    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda il link per una nuova password; risponde uguale anche se l'email non esiste")
    void requestPasswordReset(HttpServletRequest request, @Valid @RequestBody ShopPasswordResetRequest body) {
        accounts.requestPasswordReset(TenantFilter.shopDomain(request), body.email(), request.getRemoteAddr());
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Imposta la nuova password con il segreto ricevuto")
    void resetPassword(@Valid @RequestBody ShopPasswordChangeRequest body) {
        accounts.resetPassword(body);
    }
}
