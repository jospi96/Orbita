package it.orbita.ecommerce.dto;

import org.jspecify.annotations.Nullable;

/** Dati aziendali mostrati in fondo a ogni pagina. */
public record ShopFooter(
        @Nullable String companyName,
        @Nullable String vatId,
        @Nullable String address,
        @Nullable String email,
        @Nullable String phone,
        @Nullable String text) {}
