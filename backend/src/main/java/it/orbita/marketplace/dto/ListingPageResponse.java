package it.orbita.marketplace.dto;

import java.util.List;

public record ListingPageResponse(List<ListingResponse> items, long total, int page, int size) {}
