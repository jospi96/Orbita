package it.orbita.billing.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.billing.dto.BillingSettingsDto;
import it.orbita.billing.dto.BillingSettingsResponse;
import it.orbita.billing.dto.SeriesRequest;
import it.orbita.billing.dto.SeriesResponse;
import it.orbita.billing.service.BillingSettingsService;
import it.orbita.extension.dto.ExtensionResponse;
import it.orbita.extension.dto.UpdateExtensionRequest;
import it.orbita.shared.web.ApiPaths;

/** Dati fiscali, regole e sezionali dell'azienda. */
@RestController
@RequestMapping(ApiPaths.BILLING)
@Tag(name = "Fatturazione - Impostazioni")
@PreAuthorize("hasAuthority('INVOICES_MANAGE')")
class BillingSettingsController {

    private final BillingSettingsService settings;

    BillingSettingsController(BillingSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping("/settings")
    @PreAuthorize("hasAuthority('INVOICES_READ')")
    @Operation(summary = "Dati fiscali e regole; vuoti finche' l'azienda non li compila")
    BillingSettingsResponse settings() {
        return settings.get();
    }

    @PutMapping("/settings")
    @Operation(summary = "Salva dati fiscali e regole; la prima volta attiva la fatturazione")
    BillingSettingsResponse update(@Valid @RequestBody BillingSettingsDto request) {
        return settings.update(request);
    }

    @GetMapping("/series")
    @Operation(summary = "Sezionali con il prossimo numero")
    List<SeriesResponse> series() {
        return settings.series();
    }

    @PostMapping("/series")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un sezionale")
    SeriesResponse createSeries(@Valid @RequestBody SeriesRequest request) {
        return settings.createSeries(request);
    }

    @PutMapping("/series/{id}")
    @Operation(summary = "Modifica un sezionale o il suo prossimo numero")
    SeriesResponse updateSeries(@PathVariable UUID id, @Valid @RequestBody SeriesRequest request) {
        return settings.updateSeries(id, request);
    }

    @DeleteMapping("/series/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un sezionale mai usato")
    void deleteSeries(@PathVariable UUID id) {
        settings.deleteSeries(id);
    }

    @GetMapping("/providers")
    @Operation(summary = "Intermediari per lo SDI")
    List<ExtensionResponse> providers() {
        return settings.providers();
    }

    @PutMapping("/providers/{code}")
    @Operation(summary = "Attiva, disattiva o configura un intermediario per lo SDI")
    ExtensionResponse updateProvider(@PathVariable String code, @Valid @RequestBody UpdateExtensionRequest request) {
        return settings.updateProvider(code, request);
    }
}
