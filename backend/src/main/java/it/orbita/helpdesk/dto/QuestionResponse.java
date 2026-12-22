package it.orbita.helpdesk.dto;

/** Conversazione appena aperta, con il segreto del link per seguirla. */
public record QuestionResponse(String token, CustomerSupportResponse conversation) {}
