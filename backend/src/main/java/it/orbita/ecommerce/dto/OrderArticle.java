package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Prodotto del catalogo da abbinare a una riga d'ordine; prezzo in euro, IVA inclusa. */
public record OrderArticle(
        UUID variantId, String code, String title, String label, BigDecimal price, BigDecimal vatRate) {}
