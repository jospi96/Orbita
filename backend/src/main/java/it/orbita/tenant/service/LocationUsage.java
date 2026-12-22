package it.orbita.tenant.service;

import java.util.UUID;

/**
 * Punto di estensione: un modulo che ha impegni nelle sedi, come l'agenda, lo implementa per impedire
 * la chiusura di una sede ancora in uso.
 */
public interface LocationUsage {

    /** Lancia una {@code BusinessRuleException} che spiega perche' la sede non si puo' chiudere. */
    void requireClosable(UUID locationId);
}
