package it.orbita.workforce.dto;

import java.util.List;

/** Richieste e dotazioni di chi ha fatto l'accesso. */
public record MyEquipment(List<EquipmentRequestResponse> requests, List<AssignedEquipmentResponse> equipment) {}
