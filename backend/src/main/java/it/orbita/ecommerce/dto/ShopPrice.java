package it.orbita.ecommerce.dto;

import java.math.BigDecimal;

/** Importo IVA inclusa nella valuta scelta dal cliente. */
public record ShopPrice(BigDecimal amount, String currency) {}
