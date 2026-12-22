package it.orbita.billing.dto;

/** File da scaricare. */
public record BillingFile(String name, String mediaType, byte[] content) {}
