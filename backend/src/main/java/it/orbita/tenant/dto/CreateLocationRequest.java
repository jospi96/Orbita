package it.orbita.tenant.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLocationRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 300) String address,
        List<@Valid OpeningHoursDto> openingHours) {

    public List<OpeningHoursDto> openingHoursOrEmpty() {
        return openingHours == null ? List.of() : openingHours;
    }
}
