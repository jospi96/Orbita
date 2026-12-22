package it.orbita.agenda.controller;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.agenda.dto.MyAppointmentResponse;
import it.orbita.agenda.service.CustomerAppointmentService;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.shared.web.ApiPaths;

/** Appuntamenti nell'area cliente. */
@RestController
@RequestMapping(ApiPaths.CUSTOMER_AREA + "/appointments")
@Tag(name = "Area cliente - Appuntamenti")
class CustomerAppointmentController {

    private final CustomerAppointmentService appointments;

    CustomerAppointmentController(CustomerAppointmentService appointments) {
        this.appointments = appointments;
    }

    @GetMapping
    @Operation(summary = "Appuntamenti del cliente, dal piu' lontano nel futuro")
    List<MyAppointmentResponse> mine(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session) {
        return appointments.mine(session);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Il cliente disdice, con il preavviso minimo della sede")
    MyAppointmentResponse cancel(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @PathVariable UUID id) {
        return appointments.cancel(session, id);
    }
}
