package it.orbita.payroll.service;

import java.time.LocalDate;
import java.util.List;

import it.orbita.payroll.dto.PayrollMonthResponse;
import it.orbita.payroll.dto.PayrollSettingsDto;
import it.orbita.payroll.dto.SlipDifference;
import it.orbita.shared.table.DataTable;
import it.orbita.shared.table.TableFile;
import it.orbita.shared.table.TableFormat;

/** Chiusura dei mesi, pubblicazione ai dipendenti, correzioni e Libro unico. */
public interface PayrollMonthService {

    PayrollMonthResponse state(LocalDate month);

    /** Blocca i cedolini del mese; quelli dopo ne terranno conto. */
    PayrollMonthResponse close(LocalDate month);

    /** Annulla la chiusura: solo dell'ultimo mese chiuso e se non e' pubblicato. */
    PayrollMonthResponse reopen(LocalDate month);

    /** Rende visibili i cedolini del mese ai dipendenti e li avvisa. */
    PayrollMonthResponse publish(LocalDate month);

    /** Cosa e' cambiato dopo la chiusura: ore, assenze, contratti o regole. */
    List<SlipDifference> differences(LocalDate month);

    /** Aggiunge le differenze al primo mese aperto; il mese chiuso non cambia. */
    List<SlipDifference> correct(LocalDate month);

    /** Totali del mese per versamenti e dichiarazioni. */
    DataTable totals(LocalDate month);

    TableFile export(LocalDate month, TableFormat format);

    /** Libro unico del mese chiuso, in PDF. */
    TableFile register(LocalDate month);

    PayrollSettingsDto settings();

    PayrollSettingsDto updateSettings(PayrollSettingsDto request);
}
