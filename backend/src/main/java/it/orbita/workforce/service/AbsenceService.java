package it.orbita.workforce.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import it.orbita.workforce.dto.AbsenceRequest;
import it.orbita.workforce.dto.AbsenceResponse;
import it.orbita.workforce.dto.DecisionRequest;
import it.orbita.workforce.dto.LeaveAccountRequest;
import it.orbita.workforce.dto.LeaveAccountResponse;
import it.orbita.workforce.dto.LeaveArea;
import it.orbita.workforce.dto.LeaveStatements;
import it.orbita.workforce.dto.WorkCalendarDto;

/** Ferie, permessi e altre assenze, con i saldi. */
public interface AbsenceService {

    /** Saldi e assenze di chi ha fatto l'accesso. */
    LeaveArea mine();

    /** Chiede un'assenza; la malattia si comunica e basta, senza approvazione. */
    AbsenceResponse request(AbsenceRequest request);

    /** Ritira una propria assenza che non e' ancora cominciata, o non ancora approvata. */
    AbsenceResponse withdraw(UUID id);

    /** Assenze in attesa, in corso, future e degli ultimi due mesi di chi si puo' approvare. */
    List<AbsenceResponse> team();

    AbsenceResponse decide(UUID id, DecisionRequest decision);

    /** Annulla un'assenza di una persona del gruppo, anche gia' approvata. */
    AbsenceResponse cancel(UUID id);

    /** Registra un'assenza gia' approvata per conto di una persona. */
    AbsenceResponse register(UUID employeeId, AbsenceRequest request);

    /** Saldi delle persone attive. */
    List<LeaveAccountResponse> accounts();

    /** Ore di ferie e permessi maturate e non godute da chi smette di lavorare in un giorno. */
    BigDecimal unusedHours(UUID employeeId, LocalDate lastDay);

    /** Ferie e permessi di una persona a fine mese, per il cedolino. */
    LeaveStatements statements(UUID employeeId, LocalDate monthEnd);

    LeaveAccountResponse updateAccount(UUID employeeId, LeaveAccountRequest request);

    WorkCalendarDto workCalendar();

    WorkCalendarDto updateWorkCalendar(WorkCalendarDto request);
}
