package it.orbita.customer.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.web.ApiPaths;

/** Identificazione del cliente finale in prenotazione. Fase 2: registrazione con OTP. */
@RestController
@RequestMapping(ApiPaths.API_V1 + "/customers")
@Tag(name = "Clienti")
class CustomerController {

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @PostMapping("/identify")
    @Operation(summary = "Ritrova o crea il cliente da telefono, nome e cognome")
    CustomerResponse identify(@Valid @RequestBody IdentifyCustomerRequest request) {
        return customers.identify(request);
    }

    @PostMapping("/{id}/unblock")
    @Operation(summary = "Riapre la prenotazione online a un cliente bloccato per troppe assenze")
    @PreAuthorize("hasAuthority('AGENDA_EDIT_ALL')")
    CustomerResponse unblock(@PathVariable UUID id) {
        return customers.unblockOnlineBooking(id);
    }
}
