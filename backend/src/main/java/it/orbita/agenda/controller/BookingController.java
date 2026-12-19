package it.orbita.agenda.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.agenda.dto.OperatorProposalResponse;
import it.orbita.agenda.service.BookingService;
import it.orbita.shared.web.ApiPaths;

/** Ricerca della disponibilita' per la prenotazione: usata da sito, bot e backoffice. */
@RestController
@RequestMapping(ApiPaths.AGENDA + "/booking")
@Tag(name = "Agenda - Prenotazione")
class BookingController {

    private final BookingService booking;

    BookingController(BookingService booking) {
        this.booking = booking;
    }

    @GetMapping("/operators")
    @Operation(summary = "Operatori idonei ai servizi scelti, i primi proposti per priorita'")
    OperatorProposalResponse operators(@RequestParam UUID locationId, @RequestParam @NotEmpty List<UUID> serviceIds) {
        return booking.proposeOperators(locationId, serviceIds);
    }

    @GetMapping("/slots")
    @Operation(summary = "Orari di inizio liberi per un operatore in un giorno")
    List<Instant> slots(
            @RequestParam UUID locationId,
            @RequestParam UUID operatorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @NotEmpty List<UUID> serviceIds,
            @RequestParam(defaultValue = "true") boolean online) {
        return booking.freeSlots(locationId, operatorId, date, serviceIds, online);
    }
}
