package it.orbita.inventory.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import it.orbita.inventory.model.ReservationStatus;

/**
 * Prenotazione con la ripartizione per magazzino.
 *
 * @param shipments numero di magazzini da cui parte la merce: piu' di uno vuol dire spedizioni divise
 * @param chargeSplitShipments se l'azienda addebita le spedizioni in piu' (va mostrato prima di pagare)
 */
public record ReservationResponse(
        UUID id,
        String reference,
        ReservationStatus status,
        Instant expiresAt,
        List<ReservationAllocation> allocations,
        int shipments,
        boolean chargeSplitShipments) {}
