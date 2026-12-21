package it.orbita.ecommerce.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Richiesta di fattura al checkout. Serve il codice fiscale o la partita IVA; per la fattura
 * elettronica il codice destinatario SDI (7 caratteri) o la PEC. Senza indirizzo vale quello di spedizione.
 */
public record InvoiceRequest(
        @NotBlank @Size(max = 200) String name,
        @Nullable @Size(max = 20) String taxCode,
        @Nullable @Size(max = 30) String vatId,
        @Nullable @Pattern(regexp = "[A-Za-z0-9]{7}") String sdiCode,
        @Nullable @Email @Size(max = 200) String pec,
        @Nullable @Valid AddressDto address) {}
