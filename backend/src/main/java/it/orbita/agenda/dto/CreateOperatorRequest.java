package it.orbita.agenda.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Nuovo operatore: sedi in cui lavora ed eventuali competenze iniziali. */
public record CreateOperatorRequest(
        @NotBlank @Size(max = 100) String displayName,
        @PositiveOrZero int priority,
        @NotEmpty Set<UUID> locationIds,
        Set<UUID> skillIds) {

    public Set<UUID> skillIdsOrEmpty() {
        return skillIds == null ? Set.of() : Set.copyOf(skillIds);
    }
}
