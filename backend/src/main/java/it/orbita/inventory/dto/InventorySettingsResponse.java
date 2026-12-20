package it.orbita.inventory.dto;

public record InventorySettingsResponse(
        int reservationMinutes, boolean chargeSplitShipments, int reorderPeriodDays, int safetyDays) {}
