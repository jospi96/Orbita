package it.orbita.ecommerce.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record PickupOption(
        UUID id, String name, String address, @Nullable String openingHours, ShopPrice fee) {}
