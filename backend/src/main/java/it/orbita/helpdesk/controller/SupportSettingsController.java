package it.orbita.helpdesk.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.helpdesk.dto.AssistantCheckResponse;
import it.orbita.helpdesk.dto.SupportSettingsRequest;
import it.orbita.helpdesk.dto.SupportSettingsResponse;
import it.orbita.helpdesk.service.SupportSettingsService;
import it.orbita.shared.web.ApiPaths;

/** Indirizzo a cui arrivano le domande: lo sceglie chi configura il salone o il negozio. */
@RestController
@RequestMapping(ApiPaths.SUPPORT + "/settings")
@Tag(name = "Assistenza")
@PreAuthorize("hasAnyAuthority('LOCATIONS_CONFIGURE', 'STOREFRONT_MANAGE')")
class SupportSettingsController {

    private final SupportSettingsService settings;

    SupportSettingsController(SupportSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    @Operation(summary = "A chi arrivano per email le domande dei clienti")
    SupportSettingsResponse get() {
        return settings.get();
    }

    @PutMapping
    @Operation(summary = "Sceglie l'indirizzo; vuoto per gli amministratori")
    SupportSettingsResponse update(@Valid @RequestBody SupportSettingsRequest body) {
        return settings.update(body);
    }

    @PostMapping("/assistant-check")
    @Operation(summary = "Prova il collegamento con l'assistente automatico e dice cosa non va")
    AssistantCheckResponse checkAssistant() {
        return settings.checkAssistant();
    }
}
