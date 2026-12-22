package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Risposta dell'azienda, mostrata al cliente. */
public record ReturnDecisionRequest(
        boolean approved, @Nullable @Size(max = 1000) String note) {}
