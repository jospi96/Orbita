package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Email dell'ospite per il promemoria del carrello; {@code allowed} falso la cancella. */
public record CartContactRequest(
        boolean allowed,
        @Nullable @Email @Size(max = 200) String email,
        @Nullable @Size(max = 100) String firstName) {}
