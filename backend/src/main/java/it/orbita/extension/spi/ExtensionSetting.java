package it.orbita.extension.spi;

import java.util.Objects;

/**
 * Parametro di configurazione di un'estensione, compilato dall'azienda.
 *
 * @param key chiave stabile, usata dal codice dell'estensione
 * @param label etichetta mostrata nella schermata di configurazione
 * @param secret se vero il valore non torna mai ai client (password, chiavi API)
 * @param required se vero l'estensione non si attiva senza un valore
 */
public record ExtensionSetting(String key, String label, boolean secret, boolean required) {

    public ExtensionSetting {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(label, "label");
    }

    public static ExtensionSetting required(String key, String label) {
        return new ExtensionSetting(key, label, false, true);
    }

    public static ExtensionSetting optional(String key, String label) {
        return new ExtensionSetting(key, label, false, false);
    }

    public static ExtensionSetting secret(String key, String label) {
        return new ExtensionSetting(key, label, true, true);
    }
}
