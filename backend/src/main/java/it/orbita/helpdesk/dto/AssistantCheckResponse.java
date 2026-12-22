package it.orbita.helpdesk.dto;

import org.jspecify.annotations.Nullable;

/** @param problem cosa non va nel collegamento con l'assistente automatico; nullo se risponde */
public record AssistantCheckResponse(@Nullable String problem) {}
