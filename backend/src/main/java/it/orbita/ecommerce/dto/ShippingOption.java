package it.orbita.ecommerce.dto;

import java.util.UUID;

/** Tariffa disponibile per il paese scelto; il prezzo comprende le spedizioni divise quando si pagano. */
public record ShippingOption(UUID rateId, String name, ShopPrice price) {}
