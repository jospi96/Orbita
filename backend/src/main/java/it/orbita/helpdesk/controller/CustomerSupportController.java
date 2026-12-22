package it.orbita.helpdesk.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.customer.service.CustomerAccountService;
import it.orbita.helpdesk.dto.CustomerSupportResponse;
import it.orbita.helpdesk.dto.OpenSupportRequest;
import it.orbita.helpdesk.dto.SupportMessageRequest;
import it.orbita.helpdesk.service.CustomerSupportService;
import it.orbita.shared.web.ApiPaths;

/** Assistenza nell'area cliente, la stessa dal negozio online e dal salone. */
@RestController
@RequestMapping(ApiPaths.CUSTOMER_AREA + "/support")
@Tag(name = "Area cliente - Assistenza")
class CustomerSupportController {

    private final CustomerSupportService support;

    CustomerSupportController(CustomerSupportService support) {
        this.support = support;
    }

    @GetMapping
    @Operation(summary = "Richieste del cliente con i messaggi, dalla piu' recente")
    List<CustomerSupportResponse> mine(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session) {
        return support.mine(session);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Apre una richiesta di assistenza, anche su un ordine o un appuntamento")
    CustomerSupportResponse open(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @Valid @RequestBody OpenSupportRequest body) {
        return support.open(session, body);
    }

    @PostMapping("/{id}/messages")
    @Operation(summary = "Il cliente scrive ancora: la richiesta torna da gestire")
    CustomerSupportResponse write(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @PathVariable UUID id,
            @Valid @RequestBody SupportMessageRequest body) {
        return support.write(session, id, body.message());
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Il cliente ha risolto e chiude la richiesta")
    CustomerSupportResponse close(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @PathVariable UUID id) {
        return support.close(session, id);
    }
}
