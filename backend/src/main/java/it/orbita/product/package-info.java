/**
 * Modulo Catalogo prodotti: marchi del produttore, attributi personalizzati, categorie, prodotti
 * fisici e virtuali con varianti, traduzioni e import da CSV. Generico per qualsiasi attivita'.
 *
 * <p>Le giacenze non stanno qui ma nel modulo magazzino, che si riferisce alle varianti per id.
 * API pubbliche: {@code service}, {@code dto}, {@code model}.
 */
@ApplicationModule(displayName = "Catalogo prodotti")
package it.orbita.product;

import org.springframework.modulith.ApplicationModule;
