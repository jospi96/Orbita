package it.orbita.workforce.dto;

import java.util.UUID;

import it.orbita.workforce.model.EquipmentKind;

/** Un articolo o una licenza che si puo' chiedere; {@code available} se ce n'e' subito uno libero. */
public record EquipmentOption(UUID id, EquipmentKind kind, String name, boolean available) {}
