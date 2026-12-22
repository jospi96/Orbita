package it.orbita.report.dto;

/** File da scaricare o allegare. */
public record ReportFile(String name, String mediaType, byte[] content) {}
