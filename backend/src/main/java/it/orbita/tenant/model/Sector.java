package it.orbita.tenant.model;

/** Settore del tenant: decide quale template di configurazione caricare alla creazione. */
public enum Sector {
    HAIRDRESSER,
    MECHANIC,
    /** Commercio generico: aziende che vendono prodotti fisici o virtuali, anche online. */
    RETAIL
}
