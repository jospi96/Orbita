package it.orbita.billing.service;

import java.time.LocalDate;

import it.orbita.billing.dto.BillingFile;
import it.orbita.billing.dto.ReceiptRegisterResponse;

/** Registro dei corrispettivi ed esportazioni per il commercialista, per un periodo di al massimo un anno. */
public interface BillingExportService {

    ReceiptRegisterResponse receipts(LocalDate from, LocalDate to);

    BillingFile receiptsCsv(LocalDate from, LocalDate to);

    BillingFile documentsCsv(LocalDate from, LocalDate to);

    /** Archivio zip con i file XML del periodo. */
    BillingFile xmlArchive(LocalDate from, LocalDate to);
}
