package it.orbita.payroll.model;

import java.math.BigDecimal;

/**
 * Valori di legge del cedolino, con quelli del 2026 come partenza. Cambiano ogni anno: l'azienda li corregge o
 * aggiunge una nuova decorrenza senza toccare il codice.
 */
public enum TaxRule {
    EXTRA_CONTRIBUTION_THRESHOLD("Contributo aggiuntivo: retribuzione mensile da cui parte", RuleUnit.EURO, "4685"),
    EXTRA_CONTRIBUTION_PERCENT("Contributo aggiuntivo a carico del dipendente", RuleUnit.PERCENT, "1"),
    DAILY_MINIMUM("Minimale giornaliero di retribuzione", RuleUnit.EURO, "58.13"),

    LOW_INCOME("Detrazione da lavoro: prima soglia di reddito", RuleUnit.EURO, "15000"),
    MIDDLE_INCOME("Detrazione da lavoro: seconda soglia di reddito", RuleUnit.EURO, "28000"),
    HIGH_INCOME("Detrazione da lavoro: reddito oltre cui non spetta", RuleUnit.EURO, "50000"),
    LOW_DEDUCTION("Detrazione da lavoro fino alla prima soglia", RuleUnit.EURO, "1955"),
    MIDDLE_DEDUCTION("Detrazione da lavoro alla seconda soglia", RuleUnit.EURO, "1910"),
    MIDDLE_DEDUCTION_EXTRA("Detrazione da lavoro: parte che cala fra le due soglie", RuleUnit.EURO, "1190"),
    BOOST("Aumento della detrazione da lavoro", RuleUnit.EURO, "65"),
    BOOST_FROM("Aumento della detrazione: reddito oltre", RuleUnit.EURO, "25000"),
    BOOST_TO("Aumento della detrazione: reddito fino a", RuleUnit.EURO, "35000"),

    BONUS("Trattamento integrativo all'anno", RuleUnit.EURO, "1200"),
    BONUS_INCOME("Trattamento integrativo: reddito fino a", RuleUnit.EURO, "15000"),
    BONUS_ALLOWANCE("Trattamento integrativo: riduzione della detrazione nel confronto", RuleUnit.EURO, "75"),

    RELIEF("Ulteriore detrazione all'anno", RuleUnit.EURO, "1000"),
    RELIEF_FROM("Ulteriore detrazione: reddito oltre", RuleUnit.EURO, "20000"),
    RELIEF_FULL_TO("Ulteriore detrazione intera fino a", RuleUnit.EURO, "32000"),
    RELIEF_TO("Ulteriore detrazione: si azzera a", RuleUnit.EURO, "40000"),

    SEVERANCE_DIVISOR("Divisore del TFR", RuleUnit.NUMBER, "13.5"),
    SEVERANCE_CONTRIBUTION("Contributo tolto dal TFR, sull'imponibile previdenziale", RuleUnit.PERCENT, "0.5");

    private final String label;
    private final RuleUnit unit;
    private final BigDecimal initial;

    TaxRule(String label, RuleUnit unit, String initial) {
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
