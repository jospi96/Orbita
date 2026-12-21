package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Zona di spedizione con le sue tariffe; {@code allOtherCountries} la rende valida per i paesi non elencati altrove. */
public record ShippingZoneRequest(
        @NotBlank @Size(max = 100) String name,
        int position,
        boolean allOtherCountries,
        boolean active,
        @NotNull @Size(max = 250) Set<@Pattern(regexp = "[A-Z]{2}") String> countries,
        @NotNull @Size(max = 50) List<@Valid ShippingRateDto> rates) {}
