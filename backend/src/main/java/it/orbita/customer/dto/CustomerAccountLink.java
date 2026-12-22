package it.orbita.customer.dto;

/** Segreto di un link una tantum (verifica dell'email, nuova password) da mandare al cliente. */
public record CustomerAccountLink(CustomerIdentity account, String secret) {}
