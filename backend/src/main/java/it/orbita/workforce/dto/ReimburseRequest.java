package it.orbita.workforce.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Note spese rimborsate in un giorno. */
public record ReimburseRequest(
        @NotEmpty @Size(max = 200) List<@NotNull UUID> ids,
        @NotNull LocalDate paidOn) {}
