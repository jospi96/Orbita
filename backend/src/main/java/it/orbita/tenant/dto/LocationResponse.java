package it.orbita.tenant.dto;

import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

public record LocationResponse(
        UUID id, String name, String address, String timeZone, List<OpeningHoursDto> openingHours) {

    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }
}
