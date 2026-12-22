package it.orbita.notification.service.impl;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import it.orbita.agenda.dto.AppointmentLineResponse;
import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.service.BookingService;
import it.orbita.notification.model.NotificationTemplate;
import it.orbita.shared.util.Strings;
import it.orbita.tenant.dto.LocationResponse;
import it.orbita.tenant.service.LocationService;
import it.orbita.tenant.service.TenantService;

/** Testi degli avvisi sugli appuntamenti, scritti al momento dell'invio con i dati aggiornati. */
@Service
class AppointmentTextServiceImpl {

    /** Oggetto e testo di un avviso. */
    record Text(String subject, String body) {}

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingService booking;
    private final LocationService locations;
    private final TenantService tenants;

    AppointmentTextServiceImpl(BookingService booking, LocationService locations, TenantService tenants) {
        this.booking = booking;
        this.locations = locations;
        this.tenants = tenants;
    }

    Text write(NotificationTemplate template, UUID tenantId, UUID appointmentId, String customerName) {
        AppointmentResponse appointment = booking.get(appointmentId);
        LocationResponse location = locations.get(appointment.locationId());
        String company = tenants.get(tenantId).name();
        ZonedDateTime start = appointment.startsAt().atZone(location.zone());
        String when = DAY.format(start) + " alle " + TIME.format(start);
        Message message = message(template, appointment, when);
        String place = location.address() == null ? location.name() : location.name() + ", " + location.address();
        String services = appointment.lines().stream()
                .map(AppointmentLineResponse::serviceName)
                .collect(Collectors.joining(", "));
        String body = "Ciao " + customerName + ",\n\n" + message.opening() + "\n\nServizi: " + services + "\nQuando: "
                + when + "\nDove: " + place + "\n\n" + message.closing() + "\n\n" + company + "\n";
        return new Text(message.subject() + " - " + company, body);
    }

    private record Message(String subject, String opening, String closing) {}

    private static Message message(NotificationTemplate template, AppointmentResponse appointment, String when) {
        String contact = "Se non puoi venire, avvisaci appena possibile.";
        return switch (template) {
            case BOOKING_CONFIRMED ->
                new Message("Appuntamento confermato", "il tuo appuntamento è confermato.", contact);
            case RECONFIRMATION_REQUEST ->
                new Message(
                        "Confermi il tuo appuntamento?",
                        "ti ricordiamo l'appuntamento di " + when + ".",
                        "Contattaci per confermare. " + contact);
            case DAY_REMINDER ->
                new Message("Il tuo appuntamento è oggi", "ti ricordiamo l'appuntamento di oggi.", contact);
            case APPOINTMENT_RESCHEDULED ->
                new Message(
                        "Appuntamento spostato", "il tuo appuntamento è stato spostato: ecco i nuovi dati.", contact);
            case APPOINTMENT_CANCELLED ->
                new Message(
                        "Appuntamento annullato",
                        "l'appuntamento qui sotto è stato annullato.",
                        "Puoi prenotarne un altro quando vuoi.");
            case BOOKING_REJECTED -> {
                String reason = Strings.trimToNull(appointment.rejectionReason());
                yield new Message(
                        "Prenotazione non accettata",
                        "non possiamo accettare la prenotazione qui sotto."
                                + (reason == null ? "" : "\nMotivo: " + reason),
                        "Puoi scegliere un altro orario o contattarci.");
            }
            case WAITING_LIST_SLOT_FREED ->
                new Message("Si è liberato un posto", "si è liberato un posto.", "Contattaci per prenotarlo.");
            case DIRECT_MESSAGE -> throw new IllegalArgumentException("Un messaggio diretto ha gia' il suo testo");
        };
    }
}
