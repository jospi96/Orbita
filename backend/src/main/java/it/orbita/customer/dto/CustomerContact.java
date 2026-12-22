package it.orbita.customer.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.customer.model.ContactChannel;

/** Recapiti del cliente per l'invio delle notifiche. Uso interno tra moduli, mai esposto via API. */
public record CustomerContact(
        UUID id,
        String firstName,
        String lastName,
        String phone,
        @Nullable String email,
        ContactChannel preferredChannel,
        @Nullable String telegramChatId,
        boolean onlineBookingBlocked) {}
