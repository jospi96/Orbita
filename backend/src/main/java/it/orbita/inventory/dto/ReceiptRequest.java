package it.orbita.inventory.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/** Carico della merce arrivata, anche parziale. */
public record ReceiptRequest(@NotEmpty @Size(max = 500) List<@Valid ReceiptLineRequest> lines) {}
