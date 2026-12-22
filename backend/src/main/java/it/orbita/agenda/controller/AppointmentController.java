package it.orbita.agenda.controller;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.agenda.dto.AgendaEntryResponse;
import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.RejectAppointmentRequest;
import it.orbita.agenda.dto.RescheduleAppointmentRequest;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.shared.security.CurrentUser;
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
    private final CustomerAccountService customers;

    AppointmentController(BookingService booking, CustomerAccountService customers) {
        this.customers = customers;
        this.booking = booking;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Prenota un appuntamento")
    @PreAuthorize(
            "(#request.channel()?.name() != 'STAFF' or hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')) and (!#request.force() or hasAuthority('BOOKING_FORCE'))")
    AppointmentResponse book(
            @RequestHeader(name = CustomerAccountService.HEADER, required = false) @Nullable String session,
            @Valid @RequestBody BookAppointmentRequest request) {
        if (request.channel() == BookingChannel.STAFF) {
            ownUserUnless("AGENDA_EDIT_ALL").ifPresent(user -> booking.requireOwnOperator(request.operatorId(), user));
        }
        // Una sessione scaduta non deve impedire la prenotazione: si prenota da ospite.
        Optional<CustomerIdentity> customer =
                request.channel() == BookingChannel.STAFF ? Optional.empty() : customers.find(session);
        return customer.map(account -> booking.book(request, account.id())).orElseGet(() -> booking.book(request));
    }

    @GetMapping
    @Operation(summary = "Agenda della sede in un intervallo, eventualmente di un solo operatore")
    @PreAuthorize("hasAnyAuthority('AGENDA_VIEW_ALL', 'AGENDA_EDIT_OWN')")
    List<AgendaEntryResponse> agenda(
            @RequestParam UUID locationId,
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestParam(required = false) @Nullable UUID operatorId) {
        // Chi non vede tutta l'agenda vede solo gli appuntamenti del proprio operatore.
        UUID ownUserId = ownUserUnless("AGENDA_VIEW_ALL").orElse(null);
        return booking.agenda(locationId, from, to, operatorId, ownUserId);
    }

    @PostMapping("/{id}/reschedule")
    @Operation(summary = "Sposta un appuntamento (orario e/o operatore)")
    @PreAuthorize(
            "hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN') and (!#request.force() or hasAuthority('BOOKING_FORCE'))")
    AppointmentResponse reschedule(@PathVariable UUID id, @Valid @RequestBody RescheduleAppointmentRequest request) {
        ownUserUnless("AGENDA_EDIT_ALL").ifPresent(user -> {
            booking.requireOwnAppointment(id, user);
            booking.requireOwnOperator(request.operatorId(), user);
        });
        return booking.reschedule(id, request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di un appuntamento")
    @PreAuthorize("hasAnyAuthority('AGENDA_VIEW_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse get(@PathVariable UUID id) {
        ownUserUnless("AGENDA_VIEW_ALL").ifPresent(user -> booking.requireOwnAppointment(id, user));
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
        ownUserUnless("AGENDA_EDIT_ALL").ifPresent(user -> booking.requireOwnAppointment(id, user));
        return booking.cancel(id, byCustomer);
    }

    @PostMapping("/{id}/reconfirm")
    @Operation(summary = "Riconferma un appuntamento")
    @PreAuthorize("hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse reconfirm(@PathVariable UUID id) {
        ownUserUnless("AGENDA_EDIT_ALL").ifPresent(user -> booking.requireOwnAppointment(id, user));
        return booking.reconfirm(id);
    }

    @PostMapping("/{id}/no-show")
    @Operation(summary = "Segna il cliente come non presentato")
    @PreAuthorize("hasAnyAuthority('AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN')")
    AppointmentResponse noShow(@PathVariable UUID id) {
        ownUserUnless("AGENDA_EDIT_ALL").ifPresent(user -> booking.requireOwnAppointment(id, user));
        return booking.markNoShow(id);
    }

    /** L'utente a cui limitarsi se non ha il permesso su tutta l'agenda; vuoto se lo ha. */
    private static Optional<UUID> ownUserUnless(String authority) {
        return CurrentUser.hasAuthority(authority)
                ? Optional.empty()
                : Optional.of(CurrentUser.id().orElseThrow());
    }
}
