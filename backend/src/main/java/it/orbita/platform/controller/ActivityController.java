package it.orbita.platform.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.platform.dto.ActivityResponse;
import it.orbita.platform.service.ActivityService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.web.ApiPaths;

/** Registro attivita' dell'azienda corrente, per chi ne gestisce gli utenti. */
@RestController
@RequestMapping(ApiPaths.ACTIVITY)
@Tag(name = "Registro attivita'")
@PreAuthorize("hasAuthority('USERS_MANAGE')")
class ActivityController {

    private final ActivityService activities;

    ActivityController(ActivityService activities) {
        this.activities = activities;
    }

    @GetMapping
    @Operation(operationId = "companyActivity", summary = "Operazioni piu' recenti nel back office dell'azienda")
    List<ActivityResponse> latest(@RequestParam(defaultValue = "100") int limit) {
        return activities.latest(TenantContext.require(), limit);
    }
}
