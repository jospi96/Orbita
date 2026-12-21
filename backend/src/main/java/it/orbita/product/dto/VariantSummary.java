package it.orbita.product.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;

/**
 * Variante con i dati del prodotto che servono agli altri moduli (magazzino, e-commerce) per
 * mostrarla senza leggere il catalogo intero.
 *
 * @param title titolo del prodotto nella lingua predefinita del catalogo
 * @param label valori degli attributi, es. "M / Rosso"; vuoto per la variante predefinita
 * @param productStatus stato del prodotto (bozza, in vendita localmente, pubblicato online)
 */
public record VariantSummary(
        UUID id,
        UUID productId,
        String productCode,
        ProductType productType,
        String code,
        String title,
        String label,
        @Nullable String barcode,
        boolean active,
        ProductStatus productStatus) {}
