package it.orbita.marketing.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Richiesta di iscrizione dal negozio: {@code consent} e' la casella che il cliente ha spuntato. */
public record NewsletterSubscribeRequest(
        @NotBlank @Email @Size(max = 200) String email,
        @Nullable @Size(max = 100) String firstName,
        @Nullable @Size(max = 2) String language,
        boolean fromCheckout,
        @AssertTrue boolean consent) {}
