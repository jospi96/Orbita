package it.orbita.ecommerce.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Senza {@code statusId} si torna allo stato base. */
public record CustomStatusChangeRequest(@Nullable UUID statusId) {}
