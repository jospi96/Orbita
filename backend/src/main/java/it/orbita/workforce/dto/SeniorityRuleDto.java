package it.orbita.workforce.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Scatti di anzianita' di un contratto nazionale: ogni quanti mesi, quanti al massimo e di quanto. */
public record SeniorityRuleDto(
        @NotNull @Min(1) @Max(120) Integer everyMonths,
        @NotNull @Min(1) @Max(40) Integer maxSteps,
        @NotEmpty @Size(max = 100) List<@Valid @NotNull SeniorityAmountDto> amounts) {}
