package it.orbita.extension.spi;

import java.util.List;

import it.orbita.extension.model.ExtensionType;

/**
 * Estensione disponibile nella piattaforma. Ogni implementazione e' un bean Spring del modulo che la
 * fornisce (es. il modulo e-commerce per i pagamenti, la fatturazione per gli intermediari SDI).
 *
 * <p>Il codice operativo dell'estensione legge la configurazione dell'azienda corrente con
 * {@link it.orbita.extension.service.ExtensionService#configuration(String)}.
 */
public interface ExtensionProvider {

    /** Codice univoco e stabile, es. {@code PAYMENT_BANK_TRANSFER}. Maiuscolo, cifre e underscore. */
    String code();

    ExtensionType type();

    /** Nome mostrato all'azienda, es. "Bonifico bancario". */
    String displayName();

    /** Una riga su cosa fa l'estensione. */
    String description();

    /** Parametri da compilare per attivarla; vuoto se non ne servono. */
    default List<ExtensionSetting> settings() {
        return List.of();
    }
}
