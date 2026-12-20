/**
 * Modulo E-commerce: negozio online (insegne con i loro domini, menu, recensioni, footer aziendale),
 * cambi di valuta e carrello. Legge il catalogo e le disponibilita' dagli altri moduli solo tramite
 * i loro service. Checkout, ordini e resi arrivano nelle fasi successive.
 *
 * <p>API pubbliche: {@code service}, {@code dto}, {@code model}.
 */
@ApplicationModule(displayName = "E-commerce")
package it.orbita.ecommerce;

import org.springframework.modulith.ApplicationModule;
