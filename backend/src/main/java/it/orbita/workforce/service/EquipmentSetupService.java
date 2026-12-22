package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.inventory.dto.LoanStock;
import it.orbita.workforce.dto.EquipmentCatalogRequest;
import it.orbita.workforce.dto.EquipmentSettingsDto;
import it.orbita.workforce.dto.SoftwareLicenseRequest;
import it.orbita.workforce.dto.SoftwareLicenseResponse;

/** Licenze, articoli che si possono chiedere e regole sulle dotazioni. */
public interface EquipmentSetupService {

    List<SoftwareLicenseResponse> licenses();

    SoftwareLicenseResponse createLicense(SoftwareLicenseRequest request);

    SoftwareLicenseResponse updateLicense(UUID id, SoftwareLicenseRequest request);

    /** Segna il rinnovo: la scadenza va avanti di un periodo. */
    SoftwareLicenseResponse renewLicense(UUID id);

    List<LoanStock> catalog();

    List<LoanStock> updateCatalog(EquipmentCatalogRequest request);

    EquipmentSettingsDto settings();

    EquipmentSettingsDto updateSettings(EquipmentSettingsDto request);
}
