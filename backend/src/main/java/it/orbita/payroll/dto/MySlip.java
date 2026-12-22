package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import it.orbita.payroll.model.SlipKind;

/** Un proprio cedolino pubblicato dall'azienda. */
public record MySlip(LocalDate month, SlipKind kind, BigDecimal gross, BigDecimal net, boolean official) {}
