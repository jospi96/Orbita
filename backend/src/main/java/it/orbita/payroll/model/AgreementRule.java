package it.orbita.payroll.model;

import java.math.BigDecimal;

/** Regole del cedolino che dipendono dal contratto nazionale e dal settore dell'azienda. */
public enum AgreementRule {
    EMPLOYEE_PERCENT("Contributi a carico del dipendente", RuleUnit.PERCENT, "9.19"),
    /** Zero = vale quella indicata nel costo del lavoro. */
    COMPANY_PERCENT("Contributi a carico dell'azienda (0 = quelli del costo del lavoro)", RuleUnit.PERCENT, "0"),
    ACCIDENT_PERCENT("Premio INAIL", RuleUnit.PERCENT, "0"),
    THIRTEENTH_MONTH("Mese della tredicesima (da 1 a 12)", RuleUnit.MONTH, "12"),
    FOURTEENTH_MONTH("Mese della quattordicesima, se prevista (da 1 a 12)", RuleUnit.MONTH, "7"),
    SICK_INPS("L'INPS paga la malattia di queste persone", RuleUnit.YES_NO, "1"),
    SICK_FIRST_PERCENT("Malattia: paga garantita nei primi giorni", RuleUnit.PERCENT, "100"),
    SICK_EARLY_PERCENT("Malattia: paga garantita nel primo periodo", RuleUnit.PERCENT, "75"),
    SICK_LATE_PERCENT("Malattia: paga garantita nel secondo periodo", RuleUnit.PERCENT, "100"),
    MATERNITY_GRANTED_PERCENT("Maternità: paga garantita", RuleUnit.PERCENT, "100");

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
