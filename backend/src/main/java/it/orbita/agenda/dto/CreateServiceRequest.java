package it.orbita.agenda.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateServiceRequest(
        @NotBlank @Size(max = 150) String name,
        UUID categoryId,

        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2)
        BigDecimal price,

        @NotEmpty @Size(max = 20) List<@Valid ServicePhaseDto> phases,
        Set<UUID> requiredSkillIds) {

    public Set<UUID> requiredSkillIdsOrEmpty() {
        return requiredSkillIds == null ? Set.of() : Set.copyOf(requiredSkillIds);
    }
}
