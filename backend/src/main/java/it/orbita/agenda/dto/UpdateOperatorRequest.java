package it.orbita.agenda.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Modifica di un operatore: nome, priorita' di proposta, sedi, visibilita' online, colore in agenda e
 * account dello staff collegato (chi ha solo la propria agenda vede gli appuntamenti di questo operatore).
 */
public record UpdateOperatorRequest(
        @NotBlank @Size(max = 100) String displayName,
        @PositiveOrZero int priority,
        boolean bookableOnline,
        boolean active,
        @NotEmpty Set<UUID> locationIds,

        @Nullable @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Colore non valido: usare il formato #RRGGBB")
        String color,

        @Nullable UUID userId) {}
