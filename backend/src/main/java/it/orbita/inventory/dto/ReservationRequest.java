package it.orbita.inventory.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Blocca la merce di un carrello; {@code reference} identifica chi prenota (carrello, ordine).
 *
 * @param preferredWarehouseId magazzino da cui prelevare per primo, es. il punto di ritiro scelto dal
 *     cliente; conta solo se vende online, altrimenti vale l'ordine di priorita'
 */
public record ReservationRequest(
        @NotBlank @Size(max = 100) String reference,
        @NotEmpty @Size(max = 200) List<@Valid ReservationLineRequest> lines,
        @Nullable UUID preferredWarehouseId) {

    public ReservationRequest(String reference, List<ReservationLineRequest> lines) {
        this(reference, lines, null);
    }
}
