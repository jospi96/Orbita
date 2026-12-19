package it.orbita.customer.dto;

import java.util.UUID;

/** Dati del cliente visibili al canale di prenotazione: niente recapiti. */
public record CustomerResponse(
        UUID id, String firstName, String lastName, boolean registered, boolean onlineBookingBlocked) {}
