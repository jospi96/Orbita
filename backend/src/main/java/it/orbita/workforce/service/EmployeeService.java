package it.orbita.workforce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.workforce.dto.AccountOption;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.dto.EmployeeResponse;
import it.orbita.workforce.dto.EmployeeSummary;

/** Persone che lavorano per l'azienda corrente. */
public interface EmployeeService {

    /** Tutte, anche quelle non piu' attive, in ordine di cognome. */
    List<EmployeeResponse> list();

    /** Nomi e ruoli per gli altri moduli, senza dati personali ne' economici. */
    List<EmployeeSummary> directory();

    EmployeeResponse create(EmployeeRequest request);

    EmployeeResponse update(UUID id, EmployeeRequest request);

    /** Account dell'azienda che si possono collegare a una persona. */
    List<AccountOption> accounts();

    /** L'utente non fa piu' parte dell'azienda: la scheda resta, senza account. */
    void unlinkAccount(UUID userId);
}
