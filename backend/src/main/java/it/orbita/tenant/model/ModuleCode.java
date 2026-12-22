package it.orbita.tenant.model;

import java.util.EnumSet;
import java.util.Set;

/** Moduli attivabili per tenant. */
public enum ModuleCode {
    AGENDA,
    CASSA,
    MARKETING,
    ECOMMERCE,
    /** Gestione personale: persone, contratti, costo del lavoro. Serve in ogni settore. */
    PERSONNEL,
    /** Consulenza: aziende clienti, offerte e commesse. Le persone vengono da Gestione personale. */
    CONSULTING;

    /** I moduli scelti piu' quelli senza cui non funzionano. */
    public static Set<ModuleCode> withRequired(Set<ModuleCode> chosen) {
        Set<ModuleCode> all = EnumSet.noneOf(ModuleCode.class);
        all.addAll(chosen);
        if (all.contains(CONSULTING)) {
            all.add(PERSONNEL);
        }
        return all;
    }
}
