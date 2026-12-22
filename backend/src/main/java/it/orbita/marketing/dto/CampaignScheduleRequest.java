package it.orbita.marketing.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/** Quando mandare la newsletter; senza data parte subito. */
public record CampaignScheduleRequest(@Nullable Instant at) {}
