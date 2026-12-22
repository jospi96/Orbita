package it.orbita.workforce.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.CostPeriod;
import it.orbita.workforce.dto.CostSettingsDto;
import it.orbita.workforce.dto.PayAlertResponse;
import it.orbita.workforce.dto.PaySheetResponse;
import it.orbita.workforce.dto.PayTerms;

/** Contratti delle persone, costo del lavoro e controlli sui minimi. */
public interface PayService {

    PaySheetResponse sheet(UUID employeeId);

    /** Aggiunge un contratto; quello a tempo indeterminato in corso finisce il giorno prima. */
    PaySheetResponse addContract(UUID employeeId, ContractRequest request);

    PaySheetResponse updateContract(UUID employeeId, UUID contractId, ContractRequest request);

    PaySheetResponse deleteContract(UUID employeeId, UUID contractId);

    /** Chi e' sotto il minimo oggi o lo sara' al prossimo aumento gia' previsto. */
    List<PayAlertResponse> alerts();

    /**
     * Costo orario di ogni persona nel tempo, per i margini. Chi lo mostra controlla il permesso sugli
     * stipendi.
     */
    Map<UUID, List<CostPeriod>> hourlyCosts();

    /** Condizioni di ogni dipendente nel tempo, dal contratto piu' vecchio, per chi calcola le paghe. */
    Map<UUID, List<PayTerms>> terms();

    CostSettingsDto settings();

    CostSettingsDto updateSettings(CostSettingsDto request);
}
