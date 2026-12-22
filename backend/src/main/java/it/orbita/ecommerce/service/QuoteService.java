package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.QuoteArticle;
import it.orbita.ecommerce.dto.QuotePageResponse;
import it.orbita.ecommerce.dto.QuoteRequest;
import it.orbita.ecommerce.dto.QuoteResponse;
import it.orbita.ecommerce.dto.QuoteSettingsDto;
import it.orbita.ecommerce.model.QuoteStatus;

/** Preventivi nel back office. */
public interface QuoteService {

    QuotePageResponse search(@Nullable QuoteStatus status, @Nullable String q, int page, int size);

    QuoteResponse get(UUID id);

    /** Crea una bozza: il cliente la vede solo dopo {@link #send}. */
    QuoteResponse create(QuoteRequest request);

    /** Modifica il preventivo e lo riporta in bozza: va rimandato. */
    QuoteResponse update(UUID id, QuoteRequest request);

    /** Manda al cliente l'email con il link; vale anche per rimandarla. */
    QuoteResponse send(UUID id);

    QuoteResponse cancel(UUID id);

    /** Articoli del catalogo, pubblicati o no, con prezzo e disponibilita'. */
    List<QuoteArticle> articles(@Nullable String q, String currency);

    QuoteSettingsDto settings();

    QuoteSettingsDto updateSettings(QuoteSettingsDto request);
}
