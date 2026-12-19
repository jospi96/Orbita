package it.orbita.tenant.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Orari settimanali della sede: sostituiscono quelli esistenti. Lista vuota = sede chiusa. */
public record UpdateOpeningHoursRequest(@NotNull List<@Valid OpeningHoursDto> openingHours) {}
