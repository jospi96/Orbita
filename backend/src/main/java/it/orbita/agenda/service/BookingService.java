package it.orbita.agenda.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.OperatorProposalResponse;

/** Prenotazioni: proposta operatori, disponibilita', ciclo di vita dell'appuntamento. */
public interface BookingService {

    /** Operatori idonei ai servizi scelti, i primi N proposti per priorita' (RF-11, RF-12). */
    OperatorProposalResponse proposeOperators(UUID locationId, List<UUID> serviceIds);

    /** Orari di inizio liberi per l'operatore nel giorno indicato (RF-13). */
    List<Instant> freeSlots(UUID locationId, UUID operatorId, LocalDate date, List<UUID> serviceIds, boolean online);

    /** Crea l'appuntamento: online e' confermato subito ma rifiutabile entro la finestra configurata. */
    AppointmentResponse book(BookAppointmentRequest request);

    AppointmentResponse get(UUID appointmentId);

    AppointmentResponse reject(UUID appointmentId, String reason);

    AppointmentResponse cancel(UUID appointmentId, boolean byCustomer);

    AppointmentResponse reconfirm(UUID appointmentId);

    AppointmentResponse markNoShow(UUID appointmentId);
}
