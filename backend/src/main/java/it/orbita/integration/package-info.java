/**
 * Modulo Integrazioni: API pubblica con chiavi dell'azienda e webhook firmati per prodotti, ordini e
 * giacenze. Spento finche' l'azienda non lo attiva; legge e scrive solo tramite i service degli altri moduli.
 */
@ApplicationModule(displayName = "Integrazioni")
package it.orbita.integration;

import org.springframework.modulith.ApplicationModule;
