/**
 * Core - Assistenza post vendita: il cliente apre una richiesta, con il suo account anche su un
 * ordine o un appuntamento, o fa una domanda dalla home con nome ed
 * email, e lo staff risponde dal gestionale. Ogni messaggio arriva anche per email. Non conosce gli altri moduli: quelli che hanno
 * qualcosa su cui chiedere assistenza implementano {@code SupportReferenceService}.
 */
@ApplicationModule(displayName = "Assistenza")
package it.orbita.helpdesk;

import org.springframework.modulith.ApplicationModule;
