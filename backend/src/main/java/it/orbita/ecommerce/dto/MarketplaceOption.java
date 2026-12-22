package it.orbita.ecommerce.dto;

/** Marketplace su cui l'azienda ha venduto, per filtrare gli ordini. */
public record MarketplaceOption(String code, String name, long toComplete) {}
