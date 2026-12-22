package it.orbita.billing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.AddressDto;

/** Intestatario del documento. In Italia serve il codice fiscale o la partita IVA. */
public record RecipientDto(
        @NotBlank @Size(max = 200) String name,
        @Nullable @Size(max = 20) String taxCode,
        @Nullable @Size(max = 30) String vatId,
        @Nullable @Pattern(regexp = "[A-Za-z0-9]{7}") String sdiCode,
        @Nullable @Email @Size(max = 200) String pec,
        @NotNull @Valid AddressDto address) {}
