package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.payroll.model.LocalTaxKind;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Addizionale di una regione o di un comune, per un anno di reddito. */
@Entity
@Table(name = "payroll_local_tax")
public class LocalTax extends TenantScopedEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LocalTaxKind kind;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "income_year", nullable = false)
    private int incomeYear;

    /** Reddito fino al quale non si paga; se lo supera si paga su tutto. */
    @Column(name = "exempt_income", nullable = false, precision = 12, scale = 2)
    private BigDecimal exemptIncome = BigDecimal.ZERO;

    @ElementCollection
    @CollectionTable(name = "payroll_local_bracket", joinColumns = @JoinColumn(name = "tax_id"))
    @OrderColumn(name = "position")
    private List<Bracket> brackets = new ArrayList<>();

    public LocalTax() {}

    public void update(LocalTaxKind newKind, String newName, int year, BigDecimal exempt, List<Bracket> newBrackets) {
        kind = newKind;
        name = Strings.requireText(newName, "Nome");
        incomeYear = year;
        exemptIncome = exempt;
        brackets.clear();
        brackets.addAll(newBrackets);
    }

    public LocalTaxKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public int getIncomeYear() {
        return incomeYear;
    }

    public BigDecimal getExemptIncome() {
        return exemptIncome;
    }

    public List<Bracket> getBrackets() {
        return List.copyOf(brackets);
    }
}
