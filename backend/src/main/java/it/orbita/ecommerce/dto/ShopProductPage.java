package it.orbita.ecommerce.dto;

import java.util.List;

public record ShopProductPage(List<ShopProduct> items, long total, int page, int size, String currency) {}
