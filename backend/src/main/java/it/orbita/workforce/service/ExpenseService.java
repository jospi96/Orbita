package it.orbita.workforce.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.ExpenseFile;
import it.orbita.workforce.dto.ExpenseReportRequest;
import it.orbita.workforce.dto.ExpenseReportResponse;
import it.orbita.workforce.dto.ExpenseSettingsDto;
import it.orbita.workforce.dto.MyExpenses;
import it.orbita.workforce.dto.ReimburseRequest;
import it.orbita.workforce.dto.TargetExpense;

/** Trasferte e note spese. */
public interface ExpenseService {

    MyExpenses mine();

    ExpenseReportResponse create(ExpenseReportRequest request);

    ExpenseReportResponse update(UUID id, ExpenseReportRequest request);

    void delete(UUID id);

    /** Aggiunge o sostituisce la ricevuta di una spesa: PDF, JPEG o PNG. */
    ExpenseReportResponse attach(UUID id, UUID itemId, ExpenseFile file);

    ExpenseReportResponse submit(UUID id);

    ExpenseReportResponse withdraw(UUID id);

    /** Ricevuta, per chi l'ha caricata, chi approva e chi rimborsa. */
    ExpenseFile receipt(UUID id, UUID itemId);

    /** Note spese in attesa di chi si puo' approvare. */
    List<ExpenseReportResponse> toDecide();

    /** Approva, o rimanda indietro anche dopo l'approvazione se non e' ancora rimborsata. */
    ExpenseReportResponse decide(UUID id, DecisionRequest decision);

    /** Note approvate, e quelle rimborsate nell'ultimo anno. */
    List<ExpenseReportResponse> payable();

    void reimburse(ReimburseRequest request);

    ExpenseSettingsDto settings();

    ExpenseSettingsDto updateSettings(ExpenseSettingsDto request);

    /** Parte da tassare in busta paga delle note rimborsate in un periodo, per persona. */
    Map<UUID, BigDecimal> taxedReimbursements(LocalDate from, LocalDate to);

    /** Note spese approvate o rimborsate su questi lavori. */
    List<TargetExpense> onTargets(Collection<UUID> targets);
}
