package it.orbita.workforce.dto;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Perche' una richiesta approvata non si consegna. */
public record EquipmentCancelRequest(
        @Nullable @Size(max = 500) String reason) {}
