package it.orbita.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import it.orbita.billing.model.DocumentType;

/** Documento che il cliente puo' scaricare dalla pagina del suo ordine. */
public record CustomerDocumentResponse(
        UUID id, DocumentType type, String number, LocalDate issueDate, BigDecimal total) {}
