package it.orbita.payroll.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import it.orbita.payroll.dto.PayEntryRequest;
import it.orbita.payroll.dto.PayProfileDto;
import it.orbita.payroll.dto.SlipResponse;
import it.orbita.payroll.dto.SlipSummary;
import it.orbita.shared.table.TableFile;

/** Cedolini di un mese, calcolati ogni volta con i dati di adesso. */
public interface PayslipService {

    /** Dipendenti con un contratto nel mese, in ordine di cognome. */
    List<SlipSummary> month(LocalDate month);

    SlipResponse slip(LocalDate month, UUID employeeId);

    TableFile pdf(LocalDate month, UUID employeeId);

    SlipResponse addEntry(LocalDate month, UUID employeeId, PayEntryRequest request);

    SlipResponse deleteEntry(LocalDate month, UUID employeeId, UUID entryId);

    PayProfileDto profile(UUID employeeId, int year);

    PayProfileDto updateProfile(UUID employeeId, int year, PayProfileDto request);
}
