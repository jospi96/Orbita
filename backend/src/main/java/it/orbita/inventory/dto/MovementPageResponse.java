package it.orbita.inventory.dto;

import java.util.List;

public record MovementPageResponse(List<MovementResponse> items, long total, int page, int size) {}
