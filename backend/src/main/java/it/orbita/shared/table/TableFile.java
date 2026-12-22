package it.orbita.shared.table;

/** File da scaricare o allegare. */
public record TableFile(String name, String mediaType, byte[] content) {}
