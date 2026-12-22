package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.CostSettingsDto;
import it.orbita.workforce.dto.PayAlertResponse;
import it.orbita.workforce.dto.PaySheetResponse;

/** Contratti delle persone, costo del lavoro e controlli sui minimi. */
public interface PayService {

    PaySheetResponse sheet(UUID employeeId);

    /** Aggiunge un contratto; quello a tempo indeterminato in corso finisce il giorno prima. */
    PaySheetResponse addContract(UUID employeeId, ContractRequest request);

    PaySheetResponse updateContract(UUID employeeId, UUID contractId, ContractRequest request);

    PaySheetResponse deleteContract(UUID employeeId, UUID contractId);

    /** Chi e' sotto il minimo oggi o lo sara' al prossimo aumento gia' previsto. */
    List<PayAlertResponse> alerts();

    CostSettingsDto settings();

    CostSettingsDto updateSettings(CostSettingsDto request);
}
