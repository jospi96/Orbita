package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotNull;

/**
 * @param paymentReceived alla consegna: vero se il corriere o il cliente ha pagato (contrassegno)
 */
public record OrderStepRequest(@NotNull OrderStep step, boolean paymentReceived) {}
