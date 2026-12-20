package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.model.AvailabilityStatus;
import it.orbita.product.dto.PublicOption;

public record ShopVariant(
        UUID id, String code, List<PublicOption> options, ShopPrice price, AvailabilityStatus availability) {}
