package it.orbita.appearance.dto;

import it.orbita.appearance.model.UiTemplate;

public record TemplateResponse(UiTemplate code, String displayName, String description) {}
