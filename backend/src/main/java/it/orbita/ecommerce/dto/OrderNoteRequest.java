package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nota interna: il cliente non la vede. */
public record OrderNoteRequest(@NotBlank @Size(max = 1000) String note) {}
