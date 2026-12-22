package it.orbita.consulting.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Tutte le ore di un mese: quelle che mancano vengono tolte. */
public record TimesheetRequest(@NotNull @Size(max = 2000) List<@Valid TimeEntryDto> entries) {}
