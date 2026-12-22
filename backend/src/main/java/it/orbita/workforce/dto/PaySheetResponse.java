package it.orbita.workforce.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Contratti di una persona, dal piu' recente.
 *
 * @param cost costo con il contratto di oggi; nullo se oggi non ne ha uno
 */
public record PaySheetResponse(
        List<ContractResponse> contracts, @Nullable LaborCost cost) {}
