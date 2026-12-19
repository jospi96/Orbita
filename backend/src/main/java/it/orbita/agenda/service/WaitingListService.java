package it.orbita.agenda.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Lista d'attesa per giorno e fascia oraria. */
public interface WaitingListService {

    /**
     * Segna come avvisato il primo cliente in attesa per la sede e l'orario liberati.
     *
     * @return il cliente da avvisare, se presente
     */
    Optional<UUID> notifyFirstWaiting(UUID locationId, Instant freedSlotStart);
}
