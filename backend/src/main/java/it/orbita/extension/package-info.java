/**
 * Modulo Estensioni: registro delle estensioni disponibili (metodi di pagamento, consegna dei
 * prodotti virtuali, invio allo SDI, marketplace...) e loro attivazione e configurazione per azienda.
 *
 * <p>Un modulo aggiunge un'estensione dichiarando un bean che implementa
 * {@link it.orbita.extension.spi.ExtensionProvider}: il registro la trova da solo, senza modifiche al
 * core. API pubbliche: {@code spi}, {@code service}, {@code dto}, {@code model}.
 */
@ApplicationModule(displayName = "Estensioni")
package it.orbita.extension;

import org.springframework.modulith.ApplicationModule;
