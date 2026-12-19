package it.orbita.agenda.controller;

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

import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.RejectAppointmentRequest;
import it.orbita.agenda.service.BookingService;
import it.orbita.shared.web.ApiPaths;

/**
 * Ciclo di vita degli appuntamenti.
 * Fase 2: autenticazione cliente (OTP) e staff, permessi BOOKING_REJECT e BOOKING_FORCE.
 */
@RestController
@RequestMapping(ApiPaths.AGENDA + "/appointments")
@Tag(name = "Agenda - Appuntamenti")
class AppointmentController {

    private final BookingService booking;

    AppointmentController(BookingService booking) {
        this.booking = booking;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Prenota un appuntamento")
    @PreAuthorize(
            "(#request.channel()?.name() != 'STAFF' or hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')) and (!#request.force() or hasAuthority('BOOKING_FORCE'))")
    AppointmentResponse book(@Valid @RequestBody BookAppointmentRequest request) {
        return booking.book(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di un appuntamento")
    @PreAuthorize("hasAnyAuthority('AGENDA_VIEW_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse get(@PathVariable UUID id) {
        return booking.get(id);
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Rifiuta una prenotazione online entro la finestra di rifiuto")
    @PreAuthorize("hasAuthority('BOOKING_REJECT')")
    AppointmentResponse reject(@PathVariable UUID id, @Valid @RequestBody RejectAppointmentRequest request) {
        return booking.reject(id, request.reason());
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Disdice un appuntamento")
    @PreAuthorize("hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse cancel(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean byCustomer) {
        return booking.cancel(id, byCustomer);
    }

    @PostMapping("/{id}/reconfirm")
    @Operation(summary = "Riconferma un appuntamento")
    @PreAuthorize("hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse reconfirm(@PathVariable UUID id) {
        return booking.reconfirm(id);
    }

    @PostMapping("/{id}/no-show")
    @Operation(summary = "Segna il cliente come non presentato")
    @PreAuthorize("hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse noShow(@PathVariable UUID id) {
        return booking.markNoShow(id);
    }
}
