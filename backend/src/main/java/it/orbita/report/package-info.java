/**
 * Modulo Report: statistiche di vendita, margini e magazzino, esportazioni CSV ed Excel e invio
 * periodico via email. Non ha dati propri oltre agli invii programmati: legge ordini, catalogo e
 * magazzino solo tramite i service degli altri moduli.
 */
@ApplicationModule(displayName = "Report e statistiche")
package it.orbita.report;

import org.springframework.modulith.ApplicationModule;
