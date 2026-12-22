package it.orbita.consulting.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.consulting.dto.ActivityDto;
import it.orbita.consulting.dto.ConsultantOption;
import it.orbita.consulting.dto.ConsultingSettingsDto;
import it.orbita.consulting.service.ConsultingSettingsService;
import it.orbita.shared.web.ApiPaths;

/** Impostazioni della consulenza e persone da assegnare. */
@RestController
@RequestMapping(ApiPaths.CONSULTING + "")
@Tag(name = "Consulenza - Impostazioni")
@PreAuthorize("hasAnyAuthority('CONSULTING_MANAGE', 'CONSULTING_LEAD')")
class ConsultingSettingsController {

    private final ConsultingSettingsService service;

    ConsultingSettingsController(ConsultingSettingsService service) {
        this.service = service;
    }

    @GetMapping("/settings")
    @Operation(summary = "Valori proposti per le offerte")
    ConsultingSettingsDto settings() {
        return service.get();
    }

    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('CONSULTING_MANAGE')")
    @Operation(summary = "Modifica i valori proposti per le offerte")
    ConsultingSettingsDto updateSettings(@Valid @RequestBody ConsultingSettingsDto request) {
        return service.update(request);
    }

    @GetMapping("/activities")
    @PreAuthorize("hasAuthority('CONSULTING_MANAGE')")
    @Operation(summary = "Attivita' interne, che non si fatturano")
    List<ActivityDto> activities() {
        return service.activities();
    }

    @PutMapping("/activities")
    @PreAuthorize("hasAuthority('CONSULTING_MANAGE')")
    @Operation(summary = "Salva le attivita' interne")
    List<ActivityDto> updateActivities(@RequestBody @NotNull @Size(max = 100) List<@Valid ActivityDto> request) {
        return service.updateActivities(request);
    }

    @GetMapping("/consultants")
    @Operation(summary = "Persone da proporre o assegnare, senza dati economici")
    List<ConsultantOption> consultants() {
        return service.consultants();
    }
}
