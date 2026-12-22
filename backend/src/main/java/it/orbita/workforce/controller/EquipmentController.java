package it.orbita.workforce.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.dto.SerialResponse;
import it.orbita.shared.web.ApiPaths;
import it.orbita.workforce.dto.AssignedEquipmentResponse;
import it.orbita.workforce.dto.EmployeeSummary;
import it.orbita.workforce.dto.EquipmentCancelRequest;
import it.orbita.workforce.dto.EquipmentCatalogRequest;
import it.orbita.workforce.dto.EquipmentOverview;
import it.orbita.workforce.dto.EquipmentRequestResponse;
import it.orbita.workforce.dto.EquipmentSettingsDto;
import it.orbita.workforce.dto.GiveBackRequest;
import it.orbita.workforce.dto.HandoverRequest;
import it.orbita.workforce.dto.SoftwareLicenseRequest;
import it.orbita.workforce.dto.SoftwareLicenseResponse;
import it.orbita.workforce.service.EquipmentRequestService;
import it.orbita.workforce.service.EquipmentService;
import it.orbita.workforce.service.EquipmentSetupService;

/** Consegna e ritiro delle dotazioni, licenze e articoli che si possono chiedere. */
@RestController
@RequestMapping(ApiPaths.WORKFORCE + "/equipment")
@Tag(name = "Personale - Dotazioni")
@PreAuthorize("hasAuthority('EQUIPMENT_MANAGE')")
class EquipmentController {

    private final EquipmentService equipment;
    private final EquipmentRequestService requests;
    private final EquipmentSetupService setup;

    EquipmentController(EquipmentService equipment, EquipmentRequestService requests, EquipmentSetupService setup) {
        this.equipment = equipment;
        this.requests = requests;
        this.setup = setup;
    }

    @GetMapping
    @Operation(summary = "Richieste da consegnare e dotazioni in uso o restituite negli ultimi sei mesi")
    EquipmentOverview overview() {
        return equipment.overview();
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Consegna una dotazione, per una richiesta o a una persona scelta")
    AssignedEquipmentResponse handOver(@Valid @RequestBody HandoverRequest request) {
        return equipment.handOver(request);
    }

    @PostMapping("/assignments/{id}/return")
    @Operation(summary = "Registra la restituzione, il guasto o la perdita")
    AssignedEquipmentResponse giveBack(@PathVariable UUID id, @Valid @RequestBody GiveBackRequest request) {
        return equipment.giveBack(id, request);
    }

    @PostMapping("/requests/{id}/cancel")
    @Operation(summary = "Chiude una richiesta approvata che non si puo' soddisfare")
    EquipmentRequestResponse cancel(@PathVariable UUID id, @Valid @RequestBody EquipmentCancelRequest request) {
        return requests.cancel(id, request.reason());
    }

    @GetMapping("/people")
    @Operation(summary = "Persone attive a cui consegnare")
    List<EmployeeSummary> people() {
        return equipment.people();
    }

    @GetMapping("/items")
    @Operation(summary = "Cerca gli articoli fisici del catalogo")
    List<LoanStock> searchItems(@RequestParam(required = false) @Nullable String query) {
        return equipment.searchItems(query);
    }

    @GetMapping("/items/{variantId}/serials")
    @Operation(summary = "Numeri di serie in magazzino di un articolo")
    List<SerialResponse> freeSerials(@PathVariable UUID variantId) {
        return equipment.freeSerials(variantId);
    }

    @GetMapping("/catalog")
    @Operation(summary = "Articoli che le persone possono chiedere")
    List<LoanStock> catalog() {
        return setup.catalog();
    }

    @PutMapping("/catalog")
    @Operation(summary = "Sceglie gli articoli che le persone possono chiedere")
    List<LoanStock> updateCatalog(@Valid @RequestBody EquipmentCatalogRequest request) {
        return setup.updateCatalog(request);
    }

    @GetMapping("/licenses")
    @Operation(summary = "Licenze con i posti e i rinnovi")
    List<SoftwareLicenseResponse> licenses() {
        return setup.licenses();
    }

    @PostMapping("/licenses")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge una licenza")
    SoftwareLicenseResponse createLicense(@Valid @RequestBody SoftwareLicenseRequest request) {
        return setup.createLicense(request);
    }

    @PutMapping("/licenses/{id}")
    @Operation(summary = "Modifica una licenza")
    SoftwareLicenseResponse updateLicense(@PathVariable UUID id, @Valid @RequestBody SoftwareLicenseRequest request) {
        return setup.updateLicense(id, request);
    }

    @PostMapping("/licenses/{id}/renew")
    @Operation(summary = "Segna il rinnovo e sposta avanti la scadenza")
    SoftwareLicenseResponse renewLicense(@PathVariable UUID id) {
        return setup.renewLicense(id);
    }

    @GetMapping("/settings")
    @Operation(summary = "Limite di spesa e preavviso dei rinnovi")
    EquipmentSettingsDto settings() {
        return setup.settings();
    }

    /** Il limite lo cambia solo chi da' il secondo via libera, altrimenti chi consegna potrebbe toglierlo. */
    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('EQUIPMENT_MANAGE') and hasAuthority('EQUIPMENT_AUTHORIZE')")
    @Operation(summary = "Cambia il limite di spesa e il preavviso dei rinnovi")
    EquipmentSettingsDto updateSettings(@Valid @RequestBody EquipmentSettingsDto request) {
        return setup.updateSettings(request);
    }
}
