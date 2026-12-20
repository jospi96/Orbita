package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;

/** Scheda completa del prodotto con traduzioni e varianti. */
public record ProductResponse(
        UUID id,
        String code,
        ProductType type,
        ProductStatus status,
        @Nullable UUID brandId,
        @Nullable String brandName,
        BigDecimal vatRate,
        @Nullable String deliveryExtension,
        List<UUID> categoryIds,
        List<UUID> attributeIds,
        List<TranslationDto> translations,
        List<VariantResponse> variants) {}
