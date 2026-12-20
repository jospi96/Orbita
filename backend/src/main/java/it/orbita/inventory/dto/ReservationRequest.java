package it.orbita.inventory.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/** Blocca la merce di un carrello; {@code reference} identifica chi prenota (carrello, ordine). */
public record ReservationRequest(
        @NotBlank @Size(max = 100) String reference,
        @NotEmpty @Size(max = 200) List<@Valid ReservationLineRequest> lines) {}
