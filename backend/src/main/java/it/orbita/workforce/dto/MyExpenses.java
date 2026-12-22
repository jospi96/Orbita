package it.orbita.workforce.dto;

import java.util.List;

/** Note spese di chi ha fatto l'accesso, con quello che serve per scriverne una. */
public record MyExpenses(List<ExpenseReportResponse> reports, List<WorkTarget> targets, ExpenseSettingsDto settings) {}
