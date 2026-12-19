package it.orbita.platform.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.platform.dto.ActivityResponse;
import it.orbita.platform.dto.PlatformSettingsRequest;
import it.orbita.platform.dto.PlatformSettingsResponse;
import it.orbita.platform.service.ActivityService;
import it.orbita.platform.service.PlatformSettingsService;
import it.orbita.shared.web.ApiPaths;

/** Parametri globali e registro attività (super admin). */
@RestController
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequestMapping(ApiPaths.ADMIN)
@Tag(name = "Impostazioni - Piattaforma")
class PlatformSettingsController {

    private final PlatformSettingsService settings;
    private final ActivityService activities;

    PlatformSettingsController(PlatformSettingsService settings, ActivityService activities) {
        this.settings = settings;
        this.activities = activities;
    }

    @GetMapping("/settings")
    @Operation(summary = "Parametri globali")
    PlatformSettingsResponse get() {
        return settings.get();
    }

    @PutMapping("/settings")
    @Operation(summary = "Salva i parametri globali")
    PlatformSettingsResponse update(@Valid @RequestBody PlatformSettingsRequest request) {
        return settings.update(request);
    }

    @GetMapping("/activity")
    @Operation(summary = "Attività piu' recenti, eventualmente di un salone")
    List<ActivityResponse> activity(
            @RequestParam(required = false) @Nullable UUID tenantId, @RequestParam(defaultValue = "100") int limit) {
        return activities.latest(tenantId, limit);
    }
}
