package it.orbita.product.dto;

import java.util.List;

public record PublicProductPage(List<PublicProduct> items, long total, int page, int size) {}
