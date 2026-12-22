package it.orbita.ecommerce.dto;

import java.util.Map;
import java.util.UUID;

/**
 * Ordine di un marketplace da registrare in Orbita.
 *
 * @param storefrontId insegna con cui l'azienda vende su quel canale
 * @param code codice del canale, es. {@code MARKETPLACE_EBAY}
 * @param name nome mostrato, es. eBay
 * @param variants varianti dell'azienda per codice articolo del canale; quelli sconosciuti mancano
 */
public record MarketplaceOrderImport(
        UUID storefrontId, String code, String name, Map<String, UUID> variants, MarketplaceOrder order) {}
