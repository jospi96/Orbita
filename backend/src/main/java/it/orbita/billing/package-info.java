/**
 * Modulo Fatturazione: fatture elettroniche e note di credito degli ordini, sezionali e numerazioni,
 * registro dei corrispettivi, invio allo SDI tramite l'intermediario scelto dall'azienda ed esportazioni
 * per il commercialista. Riceve gli eventi del negozio online e ne legge i dati solo tramite i suoi service.
 *
 * <p>API pubbliche: {@code event}, {@code model}, {@code spi}.
 */
@ApplicationModule(displayName = "Fatturazione")
package it.orbita.billing;

import org.springframework.modulith.ApplicationModule;
