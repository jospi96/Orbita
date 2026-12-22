package it.orbita.payroll.controller;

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

import it.orbita.payroll.dto.AgreementRulesRequest;
import it.orbita.payroll.dto.AgreementRulesResponse;
import it.orbita.payroll.dto.LocalTaxRequest;
import it.orbita.payroll.dto.LocalTaxResponse;
import it.orbita.payroll.dto.PayItemRequest;
import it.orbita.payroll.dto.PayItemResponse;
import it.orbita.payroll.dto.TaxRulesRequest;
import it.orbita.payroll.dto.TaxRulesResponse;
import it.orbita.payroll.service.PayrollSetupService;
import it.orbita.shared.web.ApiPaths;

/** Regole, voci di paga e addizionali dell'azienda. */
@RestController
@RequestMapping(ApiPaths.PAYROLL)
@Tag(name = "Cedolini - Regole")
@PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
class PayrollSetupController {

    private final PayrollSetupService service;

    PayrollSetupController(PayrollSetupService service) {
        this.service = service;
    }

    @GetMapping("/tax-rules")
    @Operation(summary = "Regole di contributi e imposte per data")
    List<TaxRulesResponse> taxRules() {
        return service.taxRules();
    }

    @PostMapping("/tax-rules")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge una decorrenza")
    TaxRulesResponse createTaxRules(@Valid @RequestBody TaxRulesRequest request) {
        return service.createTaxRules(request);
    }

    @PutMapping("/tax-rules/{id}")
    @Operation(summary = "Corregge le regole di una decorrenza")
    TaxRulesResponse updateTaxRules(@PathVariable UUID id, @Valid @RequestBody TaxRulesRequest request) {
        return service.updateTaxRules(id, request);
    }

    @DeleteMapping("/tax-rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una decorrenza")
    void deleteTaxRules(@PathVariable UUID id) {
        service.deleteTaxRules(id);
    }

    @GetMapping("/agreement-rules")
    @Operation(summary = "Regole dei contratti nazionali dell'azienda")
    List<AgreementRulesResponse> agreementRules() {
        return service.agreementRules();
    }

    @PutMapping("/agreement-rules/{agreementId}")
    @Operation(summary = "Cambia le regole di un contratto nazionale")
    AgreementRulesResponse updateAgreementRules(
            @PathVariable UUID agreementId, @Valid @RequestBody AgreementRulesRequest request) {
        return service.updateAgreementRules(agreementId, request);
    }

    @GetMapping("/items")
    @Operation(summary = "Voci di paga")
    List<PayItemResponse> items() {
        return service.items();
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge una voce di paga")
    PayItemResponse createItem(@Valid @RequestBody PayItemRequest request) {
        return service.createItem(request);
    }

    @PutMapping("/items/{id}")
    @Operation(summary = "Modifica una voce di paga")
    PayItemResponse updateItem(@PathVariable UUID id, @Valid @RequestBody PayItemRequest request) {
        return service.updateItem(id, request);
    }

    @GetMapping("/local-taxes")
    @Operation(summary = "Addizionali regionali e comunali")
    List<LocalTaxResponse> localTaxes() {
        return service.localTaxes();
    }

    @PostMapping("/local-taxes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge un'addizionale")
    LocalTaxResponse createLocalTax(@Valid @RequestBody LocalTaxRequest request) {
        return service.createLocalTax(request);
    }

    @PutMapping("/local-taxes/{id}")
    @Operation(summary = "Modifica un'addizionale")
    LocalTaxResponse updateLocalTax(@PathVariable UUID id, @Valid @RequestBody LocalTaxRequest request) {
        return service.updateLocalTax(id, request);
    }

    @DeleteMapping("/local-taxes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un'addizionale")
    void deleteLocalTax(@PathVariable UUID id) {
        service.deleteLocalTax(id);
    }
}
