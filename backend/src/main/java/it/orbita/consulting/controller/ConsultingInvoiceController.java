package it.orbita.consulting.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.consulting.dto.ClientInvoiceRequest;
import it.orbita.consulting.dto.ClientInvoiceResponse;
import it.orbita.consulting.dto.ConfirmationRequest;
import it.orbita.consulting.dto.InvoiceCreditRequest;
import it.orbita.consulting.dto.InvoicingResponse;
import it.orbita.consulting.service.InvoicingService;
import it.orbita.shared.web.ApiPaths;

/** Proposte di fattura dalle ore approvate, fatture emesse e conferme dei clienti. */
@RestController
@RequestMapping(ApiPaths.CONSULTING)
@Tag(name = "Consulenza - Fatture")
@PreAuthorize("hasAuthority('CONSULTING_BILLING')")
class ConsultingInvoiceController {

    private final InvoicingService service;

    ConsultingInvoiceController(InvoicingService service) {
        this.service = service;
    }

    @GetMapping("/invoice-proposals")
    @Operation(summary = "Lavoro da fatturare fino a un mese, per cliente")
    InvoicingResponse proposals(@RequestParam LocalDate month) {
        return service.proposals(month);
    }

    @GetMapping("/invoices")
    @Operation(summary = "Fatture emesse ai clienti, dalla piu' recente")
    List<ClientInvoiceResponse> invoices() {
        return service.invoices();
    }

    @PostMapping("/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Emette la fattura con le righe scelte")
    ClientInvoiceResponse issue(@Valid @RequestBody ClientInvoiceRequest request) {
        return service.issue(request);
    }

    @PostMapping("/invoices/{id}/credit")
    @Operation(summary = "Storna la fattura con una nota di credito; il lavoro torna da fatturare")
    ClientInvoiceResponse credit(@PathVariable UUID id, @Valid @RequestBody InvoiceCreditRequest request) {
        return service.credit(id, request.reason());
    }

    @PostMapping("/hours-confirmations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda al cliente le ore da confermare")
    void askConfirmation(@Valid @RequestBody ConfirmationRequest request) {
        service.askConfirmation(request);
    }
}
