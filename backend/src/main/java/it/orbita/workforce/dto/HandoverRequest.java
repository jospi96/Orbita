package it.orbita.workforce.dto;

import java.util.UUID;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Consegna di una dotazione, per una richiesta approvata oppure a una persona scelta. Si indica una cosa
 * sola fra articolo, licenza e descrizione.
 *
 * @param serialId pezzo scelto in magazzino, per gli articoli con numero di serie
 * @param serial numero di serie scritto a mano, per gli altri
 */
public record HandoverRequest(
        @Nullable UUID requestId,
        @Nullable UUID employeeId,
        @Nullable UUID variantId,
        @Nullable UUID serialId,
        @Nullable UUID licenseId,
        @Nullable @Size(max = 300) String description,
        @Nullable @Size(max = 100) String serial,
        @Nullable @Size(max = 500) String note) {}
