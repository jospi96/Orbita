package it.orbita.marketplace.dto;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cosa pubblicare su un canale.
 *
 * @param storefrontId insegna che da' lingua, prezzi e link
 * @param allProducts tutti i prodotti pubblicati, o solo {@code productIds}
 * @param stockBuffer pezzi da tenere da parte, per non vendere due volte lo stesso
 * @param categories categoria del canale per ogni categoria del catalogo
 */
public record ChannelSetupDto(
        @NotNull UUID storefrontId,
        boolean allProducts,
        @NotNull @Size(max = 1000) Set<UUID> productIds,
        @Min(0) @Max(1000) int stockBuffer,
        @NotNull @Size(max = 500) Map<UUID, @NotBlank @Size(max = 200) String> categories) {}
