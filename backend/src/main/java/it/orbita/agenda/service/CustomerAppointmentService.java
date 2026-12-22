package it.orbita.agenda.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.agenda.dto.MyAppointmentResponse;

/** Appuntamenti visti dal cliente che e' entrato con il suo account. */
public interface CustomerAppointmentService {

    /** Quelli prenotati con l'account; se l'email e' verificata anche quelli presi con la stessa email. */
    List<MyAppointmentResponse> mine(@Nullable String session);

    /** Disdice, con il preavviso minimo della sede. */
    MyAppointmentResponse cancel(@Nullable String session, UUID appointmentId);
}
