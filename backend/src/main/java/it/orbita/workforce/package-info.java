/**
 * Modulo Gestione personale: persone, contratti, contratti nazionali con i minimi per data e costo del
 * lavoro. Serve a ogni settore e non conosce chi lo usa (consulenza, salone, negozio). Gli stipendi
 * hanno un permesso a parte.
 *
 * <p>API pubbliche: {@code service}, {@code dto}, {@code model}.
 */
@ApplicationModule(displayName = "Gestione personale")
package it.orbita.workforce;

import org.springframework.modulith.ApplicationModule;
