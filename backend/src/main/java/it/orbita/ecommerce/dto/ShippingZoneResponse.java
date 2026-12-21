package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

public record ShippingZoneResponse(
        UUID id,
        String name,
        int position,
        boolean allOtherCountries,
        boolean active,
        List<String> countries,
        List<ShippingRateDto> rates) {}
