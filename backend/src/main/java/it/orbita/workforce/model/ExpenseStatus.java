package it.orbita.workforce.model;

/** Stato di una nota spese. */
public enum ExpenseStatus {
    DRAFT,
    SUBMITTED,
    APPROVED,
    REJECTED,
    REIMBURSED;

    public boolean editable() {
        return this == DRAFT || this == REJECTED;
    }
}
