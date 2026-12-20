package it.orbita.inventory.dto;

import java.util.List;

public record StockPageResponse(List<StockRowResponse> items, long total, int page, int size) {}
