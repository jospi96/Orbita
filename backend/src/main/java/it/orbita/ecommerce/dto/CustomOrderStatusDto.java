package it.orbita.ecommerce.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderStatus;

/**
 * Stato aggiunto dall'azienda dentro uno stato base (es. "In produzione" dentro "in preparazione").
 * Lo stato base si sceglie alla creazione e non cambia piu'.
 */
public record CustomOrderStatusDto(
        @Nullable UUID id,
        @NotBlank @Size(max = 60) String name,
        @NotNull OrderStatus baseStatus,

        @Nullable @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "deve essere un colore come #aabbcc")
        String color,

        boolean visibleToCustomer,
        int position,
        boolean active) {}
