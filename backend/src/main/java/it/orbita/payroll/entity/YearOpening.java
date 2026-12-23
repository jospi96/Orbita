package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.payroll.util.YearPosition;
import it.orbita.shared.entity.TenantScopedEntity;

/**
 * Quanto una persona ha gia' ricevuto nell'anno prima del primo cedolino di Orbita, dalle paghe precedenti o da un
 * altro datore di lavoro. Serve al conguaglio.
 */
@Entity
@Table(name = "payroll_opening")
public class YearOpening extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "pay_year", nullable = false, updatable = false)
    private int year;

    /** Primo mese calcolato da Orbita: quelli prima sono negli importi qui sotto. */
    @Column(name = "from_month", nullable = false)
    private int fromMonth = 1;

    @Column(name = "contribution_base", nullable = false, precision = 12, scale = 2)
    private BigDecimal contributionBase = BigDecimal.ZERO;

    @Column(name = "extra_contribution", nullable = false, precision = 10, scale = 2)
    private BigDecimal extraContribution = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal taxable = BigDecimal.ZERO;

    @Column(name = "tax_paid", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxPaid = BigDecimal.ZERO;

    @Column(name = "exempt_sum", nullable = false, precision = 10, scale = 2)
    private BigDecimal exemptSum = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal bonus = BigDecimal.ZERO;

    @Column(name = "work_days", nullable = false)
    private int days;

    /** TFR maturato nell'anno prima di quel mese. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal severance = BigDecimal.ZERO;

    /** TFR accantonato al 31 dicembre dell'anno prima. */
    @Column(name = "severance_fund", nullable = false, precision = 12, scale = 2)
    private BigDecimal severanceFund = BigDecimal.ZERO;

    /** Contributi al fondo pensione, della persona e dell'azienda, senza TFR. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal pension = BigDecimal.ZERO;

    protected YearOpening() {}

    public YearOpening(UUID employeeId, int year) {
        this.employeeId = employeeId;
        this.year = year;
    }

    public void update(int from, YearPosition past, BigDecimal fund) {
        fromMonth = from;
        contributionBase = past.contributionBase();
        extraContribution = past.extraContribution();
        taxable = past.taxable();
        taxPaid = past.taxPaid();
        exemptSum = past.exemptSum();
        bonus = past.bonus();
        severance = past.severance();
        days = past.days();
        severanceFund = fund;
        pension = past.pension();
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public int getYear() {
        return year;
    }

    public int getFromMonth() {
        return fromMonth;
    }

    public BigDecimal getSeveranceFund() {
        return severanceFund;
    }

    public YearPosition position() {
        return new YearPosition(
                contributionBase,
                extraContribution,
                taxable,
                taxPaid,
                exemptSum,
                bonus,
                severance,
                days,
                pension,
                BigDecimal.ZERO);
    }
}
