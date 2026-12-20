package it.orbita.inventory.dto;

import java.util.UUID;

public record StockPolicyResponse(UUID productId, boolean trackStock, boolean allowBackorder) {}
