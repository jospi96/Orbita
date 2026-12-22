package it.orbita.workforce.dto;

import java.util.List;

/** Lavoro di chi consegna: richieste approvate e dotazioni in uso o restituite da poco. */
public record EquipmentOverview(List<EquipmentRequestResponse> toDeliver, List<AssignedEquipmentResponse> equipment) {}
