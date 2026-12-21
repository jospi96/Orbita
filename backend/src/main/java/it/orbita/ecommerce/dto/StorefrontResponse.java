package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record StorefrontResponse(
        UUID id,
        String name,
        boolean active,
        String basePath,
        String defaultLanguage,
        List<String> languages,
        String defaultCurrency,
        List<String> currencies,
        @Nullable String companyName,
        @Nullable String vatId,
        @Nullable String address,
        @Nullable String email,
        @Nullable String phone,
        @Nullable String footerText,
        @Nullable String heroImageUrl,
        List<String> domains) {}
