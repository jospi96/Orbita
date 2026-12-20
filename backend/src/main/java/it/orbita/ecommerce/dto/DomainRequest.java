package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dominio o sottodominio, es. negozio.it oppure shop.negozio.it (senza http e senza percorso). */
public record DomainRequest(@NotBlank @Size(max = 253) String domain) {}
