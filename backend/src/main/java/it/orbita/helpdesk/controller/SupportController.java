package it.orbita.helpdesk.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.helpdesk.dto.SupportMessageRequest;
import it.orbita.helpdesk.dto.SupportPageResponse;
import it.orbita.helpdesk.dto.SupportRequestResponse;
import it.orbita.helpdesk.model.SupportStatus;
import it.orbita.helpdesk.service.SupportService;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.web.ApiPaths;

/** Assistenza ai clienti nel gestionale. */
@RestController
@RequestMapping(ApiPaths.SUPPORT + "/requests")
@Tag(name = "Assistenza")
@PreAuthorize("hasAuthority('SUPPORT_MANAGE')")
class SupportController {

    private final SupportService support;

    SupportController(SupportService support) {
        this.support = support;
    }

    @GetMapping
    @Operation(summary = "Richieste dei clienti, dall'ultimo messaggio")
    SupportPageResponse search(
            @RequestParam(required = false) @Nullable SupportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return support.search(status, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Richiesta con i messaggi e i recapiti del cliente")
    SupportRequestResponse get(@PathVariable UUID id) {
        return support.get(id);
    }

    @PostMapping("/{id}/messages")
    @Operation(summary = "Risponde al cliente, che riceve anche un'email")
    SupportRequestResponse answer(@PathVariable UUID id, @Valid @RequestBody SupportMessageRequest body) {
        return support.answer(id, CurrentUser.displayName().orElse("Assistenza"), body.message());
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Chiude la richiesta")
    SupportRequestResponse close(@PathVariable UUID id) {
        return support.close(id);
    }

    @PostMapping("/{id}/reopen")
    @Operation(summary = "Riapre una richiesta chiusa")
    SupportRequestResponse reopen(@PathVariable UUID id) {
        return support.reopen(id);
    }
}
