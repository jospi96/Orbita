package it.orbita.identity.dto;

import java.util.List;

public record PlatformUserPageResponse(List<PlatformUserResponse> items, long total, int page, int size) {

    public PlatformUserPageResponse {
        items = List.copyOf(items);
    }
}
