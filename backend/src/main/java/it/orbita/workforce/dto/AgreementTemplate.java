package it.orbita.workforce.dto;

/** Contratto nazionale gia' compilato, da copiare nell'azienda e poi correggere. */
public record AgreementTemplate(String code, AgreementRequest agreement) {}
