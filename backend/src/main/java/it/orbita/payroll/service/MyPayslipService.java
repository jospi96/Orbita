package it.orbita.payroll.service;

import java.time.LocalDate;
import java.util.List;

import it.orbita.payroll.dto.MySlip;
import it.orbita.payroll.model.SlipKind;
import it.orbita.shared.table.TableFile;

/** I cedolini pubblicati di chi ha fatto l'accesso. */
public interface MyPayslipService {

    List<MySlip> mine();

    TableFile pdf(LocalDate month, SlipKind kind);
}
