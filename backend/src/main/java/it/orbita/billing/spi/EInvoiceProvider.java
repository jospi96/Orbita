package it.orbita.billing.spi;

import java.util.Map;
import java.util.Optional;

import it.orbita.extension.model.ExtensionType;
import it.orbita.extension.spi.ExtensionProvider;

/**
 * Intermediario che trasmette le fatture allo SDI. Ogni implementazione e' un'estensione: l'azienda ne
 * attiva una con le sue credenziali. Senza estensioni attive si scarica il file XML e lo si carica a mano.
 */
public interface EInvoiceProvider extends ExtensionProvider {

    @Override
    default ExtensionType type() {
        return ExtensionType.E_INVOICING;
    }

    /** Codice fiscale italiano dell'intermediario, da scrivere nel file come trasmittente. */
    String transmitterId();

    /**
     * Trasmette il file.
     *
     * @return riferimento con cui chiedere l'esito
     * @throws EInvoiceException se il file non e' partito
     */
    String send(EInvoiceFile file, Map<String, String> configuration);

    /** Esito dello SDI, vuoto se non e' ancora arrivato. */
    Optional<SdiOutcome> outcome(String reference, Map<String, String> configuration);
}
