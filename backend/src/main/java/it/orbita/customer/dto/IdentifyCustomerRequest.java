package it.orbita.customer.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Identificazione del cliente finale in prenotazione (ospite): telefono + nome + cognome. */
public record IdentifyCustomerRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 30) String phone,
        @Email @Size(max = 254) String email,

        @AssertTrue(message = "Il consenso privacy e' obbligatorio")
        boolean privacyConsent,

        boolean marketingConsent) {}
