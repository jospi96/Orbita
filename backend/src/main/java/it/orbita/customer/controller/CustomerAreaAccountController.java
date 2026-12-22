package it.orbita.customer.controller;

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

import it.orbita.customer.dto.CustomerEmailRequest;
import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.dto.CustomerLinkRequest;
import it.orbita.customer.dto.CustomerLoginRequest;
import it.orbita.customer.dto.CustomerPasswordRequest;
import it.orbita.customer.dto.CustomerProfileRequest;
import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.customer.service.CustomerAreaService;
import it.orbita.shared.web.ApiPaths;

/** Account del cliente nell'area cliente dell'azienda. Chi e' entrato manda il suo segreto nell'header. */
@RestController
@RequestMapping(ApiPaths.CUSTOMER_AREA + "/account")
@Tag(name = "Area cliente - Account")
class CustomerAreaAccountController {

    private final CustomerAccountService accounts;
    private final CustomerAreaService area;

    CustomerAreaAccountController(CustomerAccountService accounts, CustomerAreaService area) {
        this.accounts = accounts;
        this.area = area;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un account ed entra")
    CustomerSession register(HttpServletRequest request, @Valid @RequestBody CustomerRegisterRequest body) {
        return area.register(body, request.getRemoteAddr());
    }

    @PostMapping("/login")
    @Operation(summary = "Entra con email e password")
    CustomerSession login(HttpServletRequest request, @Valid @RequestBody CustomerLoginRequest body) {
        return accounts.login(body.email(), body.password(), request.getRemoteAddr());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Chiude la sessione")
    void logout(@RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session) {
        accounts.logout(session);
    }

    @GetMapping
    @Operation(summary = "Dati dell'account")
    CustomerIdentity me(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session) {
        return accounts.require(session);
    }

    @PutMapping
    @Operation(summary = "Cambia nome, cognome e telefono")
    CustomerIdentity update(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @Valid @RequestBody CustomerProfileRequest body) {
        return accounts.update(session, body);
    }

    @PostMapping("/verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda di nuovo l'email di verifica")
    void sendVerification(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session) {
        area.sendVerification(session);
    }

    @PostMapping("/verification/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Verifica l'email con il segreto ricevuto")
    void verify(@Valid @RequestBody CustomerLinkRequest body) {
        accounts.verifyEmail(body.token());
    }

    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda il link per una nuova password; risponde uguale anche se l'email non esiste")
    void requestPasswordReset(HttpServletRequest request, @Valid @RequestBody CustomerEmailRequest body) {
        area.requestPasswordReset(body.email(), request.getRemoteAddr());
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Imposta la nuova password con il segreto ricevuto")
    void resetPassword(@Valid @RequestBody CustomerPasswordRequest body) {
        accounts.resetPassword(body.token(), body.password());
    }
}
