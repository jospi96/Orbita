package it.orbita.ecommerce.dto;

import java.util.List;

public record ShopReturnPageResponse(List<ShopReturnResponse> items, long total, int page, int size) {}
