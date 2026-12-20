package it.orbita.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Impostazioni di magazzino.
 *
 * @param reservationMinutes durata della prenotazione al checkout
 * @param chargeSplitShipments addebito delle spedizioni in piu' quando l'ordine e' diviso
 * @param reorderPeriodDays giorni di vendite su cui si calcola la media del riordino
 * @param safetyDays scorta di sicurezza in giorni, oltre ai giorni di consegna
 */
public record InventorySettingsRequest(
        @Min(1) @Max(240) int reservationMinutes,
        boolean chargeSplitShipments,
        @Min(1) @Max(365) int reorderPeriodDays,
        @Min(0) @Max(365) int safetyDays) {}
