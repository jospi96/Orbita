/**
 * Modulo Cedolini: regole di contributi e imposte con le loro date, voci di paga, dati fiscali delle persone
 * e calcolo dal lordo al netto. Contratti, presenze e assenze arrivano dalla Gestione personale; non conosce
 * chi scrive le ore (consulenza, salone, negozio).
 *
 * <p>API pubbliche: {@code service}, {@code dto}, {@code model}.
 */
@ApplicationModule(displayName = "Cedolini")
package it.orbita.payroll;

import org.springframework.modulith.ApplicationModule;
