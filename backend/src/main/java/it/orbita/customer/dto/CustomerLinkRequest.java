package it.orbita.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code token}: il segreto ricevuto via email. */
public record CustomerLinkRequest(@NotBlank @Size(max = 100) String token) {}
