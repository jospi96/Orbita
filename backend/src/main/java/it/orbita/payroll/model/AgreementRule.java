package it.orbita.payroll.model;

import java.math.BigDecimal;

/** Regole del cedolino che dipendono dal contratto nazionale e dal settore dell'azienda. */
public enum AgreementRule {
    EMPLOYEE_PERCENT("Contributi a carico del dipendente", RuleUnit.PERCENT, "9.19"),
    /** Zero = vale quella indicata nel costo del lavoro. */
    COMPANY_PERCENT("Contributi a carico dell'azienda (0 = quelli del costo del lavoro)", RuleUnit.PERCENT, "0"),
    ACCIDENT_PERCENT("Premio INAIL", RuleUnit.PERCENT, "0");

    private final String label;
    private final RuleUnit unit;
    private final BigDecimal initial;

    AgreementRule(String label, RuleUnit unit, String initial) {
        this.label = label;
        this.unit = unit;
        this.initial = new BigDecimal(initial);
    }

    public String label() {
        return label;
    }

    public RuleUnit unit() {
        return unit;
    }

    public BigDecimal initial() {
        return initial;
    }
}
