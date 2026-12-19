package it.orbita.appearance.dto;

import it.orbita.appearance.model.UiTemplate;

/** Template grafico disponibile, con nome e descrizione da mostrare nell'editor. */
public record TemplateResponse(UiTemplate code, String displayName, String description) {}
