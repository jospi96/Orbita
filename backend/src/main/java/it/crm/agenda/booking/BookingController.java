package it.crm.agenda.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import it.crm.agenda.staff.Operator;

/**
 * API di prenotazione, usate da sito, bot e backoffice.
 * TODO: autenticazione cliente (OTP) e staff, controllo permessi BOOKING_REJECT / BOOKING_FORCE.
 */
@RestController
@RequestMapping("/api/agenda")
class BookingController {

    private final BookingService booking;

    BookingController(BookingService booking) {
        this.booking = booking;
    }

    record OperatorOption(UUID id, String displayName) {
        static OperatorOption of(Operator o) {
            return new OperatorOption(o.getId(), o.getDisplayName());
        }
    }

    record ProposalDto(List<OperatorOption> proposed, List<OperatorOption> others) {
    }

    record LineDto(UUID serviceId, String serviceName, int durationMinutes, java.math.BigDecimal price) {
    }

    record AppointmentDto(UUID id, UUID customerId, UUID locationId, UUID operatorId, Instant startsAt,
            Instant endsAt, AppointmentStatus status, BookingChannel channel, Instant rejectableUntil,
            boolean forced, List<LineDto> lines) {
        static AppointmentDto of(Appointment a) {
            return new AppointmentDto(a.getId(), a.getCustomerId(), a.getLocationId(), a.getOperatorId(),
                    a.getStartsAt(), a.getEndsAt(), a.getStatus(), a.getChannel(), a.getRejectableUntil(),
                    a.isForced(), a.getLines().stream()
                            .map(l -> new LineDto(l.getServiceId(), l.getServiceName(), l.getDurationMinutes(),
                                    l.getPrice()))
                            .toList());
        }
    }

    record BookRequest(@NotNull UUID customerId, @NotNull UUID locationId, @NotNull UUID operatorId,
            @NotNull Instant startsAt, @NotEmpty List<UUID> serviceIds, @NotNull BookingChannel channel,
            boolean force) {
    }

    record RejectRequest(String reason) {
    }

    @GetMapping("/booking/operators")
    ProposalDto operators(@RequestParam UUID locationId, @RequestParam List<UUID> serviceIds) {
        OperatorProposer.Proposal p = booking.proposeOperators(locationId, serviceIds);
        return new ProposalDto(p.proposed().stream().map(OperatorOption::of).toList(),
                p.others().stream().map(OperatorOption::of).toList());
    }

    @GetMapping("/booking/slots")
    List<Instant> slots(@RequestParam UUID locationId, @RequestParam UUID operatorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam List<UUID> serviceIds, @RequestParam(defaultValue = "true") boolean online) {
        return booking.freeSlots(locationId, operatorId, date, serviceIds, online);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    AppointmentDto book(@Valid @RequestBody BookRequest r) {
        return AppointmentDto.of(booking.book(new BookingService.BookingRequest(r.customerId(), r.locationId(),
                r.operatorId(), r.startsAt(), r.serviceIds(), r.channel(), r.force())));
    }

    @GetMapping("/appointments/{id}")
    AppointmentDto get(@PathVariable UUID id) {
        return AppointmentDto.of(booking.get(id));
    }

    @PostMapping("/appointments/{id}/reject")
    AppointmentDto reject(@PathVariable UUID id, @RequestBody RejectRequest request) {
        return AppointmentDto.of(booking.reject(id, request.reason()));
    }

    @PostMapping("/appointments/{id}/cancel")
    AppointmentDto cancel(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean byCustomer) {
        return AppointmentDto.of(booking.cancel(id, byCustomer));
    }

    @PostMapping("/appointments/{id}/reconfirm")
    AppointmentDto reconfirm(@PathVariable UUID id) {
        return AppointmentDto.of(booking.reconfirm(id));
    }

    @PostMapping("/appointments/{id}/no-show")
    AppointmentDto noShow(@PathVariable UUID id) {
        return AppointmentDto.of(booking.markNoShow(id));
    }
}
