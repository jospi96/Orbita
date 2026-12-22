package it.orbita.ecommerce.dto;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.Min;

import org.jspecify.annotations.Nullable;

/**
 * Merce rientrata.
 *
 * @param restock pezzi che tornano vendibili, per posizione della riga nel reso; se manca rientrano tutti
 * @param warehouseId dove rientrano; nullo per il magazzino da cui erano partiti
 */
public record ReturnReceiptRequest(
        @Nullable Map<Integer, @Min(0) Integer> restock,
        @Nullable UUID warehouseId) {}
