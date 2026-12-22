package it.orbita.ecommerce.dto;

/**
 * Marketplace da cui arriva un ordine.
 *
 * @param orderId numero dell'ordine sul marketplace
 */
public record MarketplaceInfo(String code, String name, String orderId) {}
