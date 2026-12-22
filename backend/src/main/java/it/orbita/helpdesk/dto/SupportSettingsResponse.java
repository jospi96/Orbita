package it.orbita.helpdesk.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * @param staffEmail indirizzo scelto dall'azienda; nullo se non l'ha scelto
 * @param recipients indirizzi a cui arrivano davvero le domande dei clienti
 */
public record SupportSettingsResponse(@Nullable String staffEmail, List<String> recipients) {}
