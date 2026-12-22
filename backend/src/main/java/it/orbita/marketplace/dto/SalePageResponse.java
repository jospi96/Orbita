package it.orbita.marketplace.dto;

import java.util.List;

public record SalePageResponse(List<SaleResponse> items, long total, int page, int size) {}
