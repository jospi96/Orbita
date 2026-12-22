package it.orbita.consulting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo dello storno, scritto nella nota di credito. */
public record InvoiceCreditRequest(
        @NotBlank @Size(max = 200) String reason) {}
