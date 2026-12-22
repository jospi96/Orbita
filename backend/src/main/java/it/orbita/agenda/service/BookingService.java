package it.orbita.agenda.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.agenda.dto.AgendaEntryResponse;
import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.OperatorProposalResponse;
import it.orbita.agenda.dto.RescheduleAppointmentRequest;

/** Prenotazioni: proposta operatori, disponibilita', ciclo di vita dell'appuntamento. */
public interface BookingService {

    /** Operatori idonei ai servizi scelti, i primi N proposti per priorita' (RF-11, RF-12). */
    OperatorProposalResponse proposeOperators(UUID locationId, List<UUID> serviceIds);

    /** Orari di inizio liberi per l'operatore nel giorno indicato (RF-13). */
    List<Instant> freeSlots(UUID locationId, UUID operatorId, LocalDate date, List<UUID> serviceIds, boolean online);

    /** Crea l'appuntamento: online e' confermato subito ma rifiutabile entro la finestra configurata. */
    AppointmentResponse book(BookAppointmentRequest request);

    /** Come sopra, per un cliente entrato con il suo account: l'appuntamento compare nella sua area. */
    AppointmentResponse book(BookAppointmentRequest request, UUID accountId);

    AppointmentResponse get(UUID appointmentId);

    /**
     * Appuntamenti della sede che si sovrappongono a [from, to), esclusi rifiutati e disdetti.
     * Con {@code ownUserId} solo quelli dell'operatore collegato a quell'utente.
     */
    List<AgendaEntryResponse> agenda(
            UUID locationId, Instant from, Instant to, @Nullable UUID operatorId, @Nullable UUID ownUserId);

    /** Rifiuta l'operazione se l'appuntamento non e' di un operatore collegato all'utente. */
    void requireOwnAppointment(UUID appointmentId, UUID userId);

    /** Rifiuta l'operazione se l'operatore non e' collegato all'utente. */
    void requireOwnOperator(UUID operatorId, UUID userId);

    /** Sposta l'appuntamento con le stesse regole della prenotazione dello staff. */
    AppointmentResponse reschedule(UUID appointmentId, RescheduleAppointmentRequest request);

    AppointmentResponse reject(UUID appointmentId, String reason);

    AppointmentResponse cancel(UUID appointmentId, boolean byCustomer);

    AppointmentResponse reconfirm(UUID appointmentId);

    AppointmentResponse markNoShow(UUID appointmentId);
}
