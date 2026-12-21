package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Indirizzo di spedizione o di fatturazione; il paese e' un codice ISO a due lettere (es. IT). */
public record AddressDto(
        @NotBlank @Size(max = 300) String line,
        @NotBlank @Size(max = 20) String postalCode,
        @NotBlank @Size(max = 100) String city,
        @Nullable @Size(max = 50) String province,
        @NotBlank @Pattern(regexp = "[A-Z]{2}") String country) {}
