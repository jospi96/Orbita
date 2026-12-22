package it.orbita.marketplace.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import it.orbita.marketplace.model.ChannelKind;

/**
 * Un canale con la configurazione dell'azienda.
 *
 * @param enabled se l'estensione e' attiva
 * @param setup cosa pubblica; nullo finche' non si configura
 * @param feedUrl indirizzo segreto del catalogo, per i canali che lo leggono
 * @param feedReadAt ultima lettura del catalogo da parte del canale
 * @param ordersToComplete ordini arrivati dal canale a cui manca qualcosa
 */
public record ChannelResponse(
        String code,
        String name,
        String description,
        ChannelKind kind,
        boolean enabled,
        @Nullable ChannelSetupDto setup,
        @Nullable String feedUrl,
        @Nullable Instant feedReadAt,
        @Nullable Instant lastSyncAt,
        @Nullable String lastError,
        boolean syncRequested,
        long published,
        long errors,
        long ordersToComplete) {}
