/**
 * Modulo Magazzino: magazzini con opzione "vendita online" e priorita', giacenze per variante,
 * movimenti tracciati, prenotazioni a tempo per il checkout, vendita sotto zero per prodotto e
 * soglie di riordino. Serve all'e-commerce e alla futura cassa in sede.
 *
 * <p>Le varianti sono del catalogo prodotti e si riferiscono solo per id (nessuna foreign key).
 * API pubbliche: {@code service}, {@code dto}, {@code model}, {@code event}.
 */
@ApplicationModule(displayName = "Magazzino")
package it.orbita.inventory;

import org.springframework.modulith.ApplicationModule;
