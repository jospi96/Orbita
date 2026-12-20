package it.orbita.inventory.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dao.InventorySettingsRepository;
import it.orbita.inventory.dto.InventorySettingsRequest;
import it.orbita.inventory.dto.InventorySettingsResponse;
import it.orbita.inventory.entity.InventorySettings;
import it.orbita.inventory.service.InventorySettingsService;

/** Impostazioni di magazzino; senza riga valgono i valori predefiniti (15 minuti, spedizioni assorbite). */
@Service
@Transactional(readOnly = true)
class InventorySettingsServiceImpl implements InventorySettingsService {

    private final InventorySettingsRepository settings;

    InventorySettingsServiceImpl(InventorySettingsRepository settings) {
        this.settings = settings;
    }

    @Override
    public InventorySettingsResponse get() {
        return toResponse(current());
    }

    @Override
    @Transactional
    public InventorySettingsResponse update(InventorySettingsRequest request) {
        InventorySettings current = current();
        current.update(request.reservationMinutes(), request.chargeSplitShipments());
        current.updateReorder(request.reorderPeriodDays(), request.safetyDays());
        return toResponse(settings.save(current));
    }

    private InventorySettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(InventorySettings::new);
    }

    private static InventorySettingsResponse toResponse(InventorySettings s) {
        return new InventorySettingsResponse(
                s.getReservationMinutes(), s.isChargeSplitShipments(), s.getReorderPeriodDays(), s.getSafetyDays());
    }
}
