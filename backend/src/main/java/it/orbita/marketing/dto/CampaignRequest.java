package it.orbita.marketing.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Testo di una newsletter. Il testo e' semplice: una riga vuota separa i paragrafi, gli indirizzi
 * diventano link e {@code {nome}} diventa il nome dell'iscritto.
 *
 * @param language solo gli iscritti di questa lingua; nullo = tutti
 * @param productIds prodotti da mostrare sotto il testo
 */
public record CampaignRequest(
        @NotNull UUID storefrontId,
        @NotBlank @Size(max = 150) String subject,
        @NotBlank @Size(max = 10000) String body,
        @Nullable @Size(max = 2) String language,
        @NotNull @Size(max = 12) List<UUID> productIds) {}
