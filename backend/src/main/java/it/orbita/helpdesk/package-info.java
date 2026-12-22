/**
 * Core - Assistenza post vendita: il cliente con un account apre una richiesta, anche su un ordine o un
 * appuntamento, e lo staff risponde dal gestionale. Non conosce gli altri moduli: quelli che hanno
 * qualcosa su cui chiedere assistenza implementano {@code SupportReferenceService}.
 */
@ApplicationModule(displayName = "Assistenza")
package it.orbita.helpdesk;

import org.springframework.modulith.ApplicationModule;
