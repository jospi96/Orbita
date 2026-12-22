package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.exception.WorkforceErrorCode;
import it.orbita.workforce.model.ExpenseStatus;
import it.orbita.workforce.model.TripArea;

/** Nota spese di una persona, con o senza una trasferta. */
@Entity
@Table(name = "workforce_expense_report")
public class ExpenseReport extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripArea area;

    @Column(length = 200)
    private @Nullable String destination;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    /** Lavoro per cui si e' speso, per esempio una commessa. L'id e' di un altro modulo. */
    @Column(name = "target_id")
    private @Nullable UUID targetId;

    @Column(name = "target_label", length = 300)
    private @Nullable String targetLabel;

    /** Giorni con l'indennita' di trasferta. */
    @Column(name = "allowance_days", nullable = false, precision = 5, scale = 1)
    private BigDecimal allowanceDays = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal allowance = BigDecimal.ZERO;

    /** Parte del rimborso che va tassata in busta paga. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal taxable = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseStatus status = ExpenseStatus.DRAFT;

    @Column(name = "submitted_at")
    private @Nullable Instant submittedAt;

    @Column(name = "decided_by", length = 150)
    private @Nullable String decidedBy;

    @Column(length = 500)
    private @Nullable String reason;

    @Column(name = "reimbursed_on")
    private @Nullable LocalDate reimbursedOn;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "report_id", nullable = false)
    @OrderBy("position")
    private List<ExpenseItem> items = new ArrayList<>();

    protected ExpenseReport() {}

    public ExpenseReport(UUID employeeId) {
        this.employeeId = employeeId;
    }

    public record Details(
            String title,
            TripArea area,
            @Nullable String destination,
            LocalDate startsOn,
            LocalDate endsOn,
            @Nullable UUID targetId,
            @Nullable String targetLabel,
            BigDecimal allowanceDays,
            BigDecimal allowance) {}

    /** @param id spesa gia' presente da modificare; nullo per una nuova */
    public record ItemChange(@Nullable UUID id, ExpenseItem.Data data) {}

    public void update(Details details) {
        requireEditable();
        if (details.endsOn().isBefore(details.startsOn())) {
            throw new DomainValidationException("La fine non puo' precedere l'inizio");
        }
        long days = ChronoUnit.DAYS.between(details.startsOn(), details.endsOn()) + 1;
        if (details.allowanceDays().compareTo(BigDecimal.valueOf(days)) > 0) {
            throw new DomainValidationException("I giorni di indennita' superano la durata della trasferta");
        }
        title = Strings.requireText(details.title(), "Titolo");
        area = details.area();
        destination = area == TripArea.NONE ? null : Strings.trimToNull(details.destination());
        startsOn = details.startsOn();
        endsOn = details.endsOn();
        targetId = details.targetId();
        targetLabel = details.targetLabel();
        allowanceDays = area == TripArea.NONE ? BigDecimal.ZERO : details.allowanceDays();
        allowance = area == TripArea.NONE ? BigDecimal.ZERO : details.allowance();
    }

    /** Sostituisce le spese mantenendo l'id, e quindi la ricevuta, di quelle che restano. */
    public void replaceItems(List<ItemChange> changes) {
        requireEditable();
        Map<UUID, ExpenseItem> current =
                items.stream().collect(Collectors.toMap(ExpenseItem::getId, Function.identity()));
        List<ExpenseItem> result = new ArrayList<>();
        for (ItemChange change : changes) {
            ExpenseItem item = change.id() == null ? null : current.remove(change.id());
            if (item == null) {
                item = new ExpenseItem(result.size(), change.data());
            } else {
                item.update(result.size(), change.data());
            }
            result.add(item);
        }
        items.clear();
        items.addAll(result);
    }

    public void tax(BigDecimal amount) {
        taxable = amount;
    }

    public void submit(Instant now) {
        requireEditable();
        status = ExpenseStatus.SUBMITTED;
        submittedAt = now;
        decidedBy = null;
        reason = null;
    }

    public void withdraw() {
        require(ExpenseStatus.SUBMITTED, "La nota spese non e' in attesa di approvazione");
        status = ExpenseStatus.DRAFT;
        submittedAt = null;
    }

    public void approve(String by) {
        require(ExpenseStatus.SUBMITTED, "La nota spese non e' in attesa di approvazione");
        status = ExpenseStatus.APPROVED;
        decidedBy = by;
    }

    /** Rimanda indietro una nota in attesa, o gia' approvata ma non rimborsata. */
    public void reject(String by, @Nullable String why) {
        if (status != ExpenseStatus.SUBMITTED && status != ExpenseStatus.APPROVED) {
            throw state("La nota spese non si puo' piu' rimandare indietro");
        }
        status = ExpenseStatus.REJECTED;
        decidedBy = by;
        reason = Strings.trimToNull(why);
    }

    public void reimburse(LocalDate day) {
        require(ExpenseStatus.APPROVED, "Si rimborsano solo le note spese approvate");
        status = ExpenseStatus.REIMBURSED;
        reimbursedOn = day;
    }

    public void requireEditable() {
        if (!status.editable()) {
            throw state("La nota spese e' gia' stata mandata");
        }
    }

    private void require(ExpenseStatus expected, String message) {
        if (status != expected) {
            throw state(message);
        }
    }

    private static InvalidStateException state(String message) {
        return new InvalidStateException(WorkforceErrorCode.EXPENSE_STATE, message);
    }

    public BigDecimal total() {
        return items.stream().map(ExpenseItem::getAmount).reduce(allowance, BigDecimal::add);
    }

    public BigDecimal rebillable() {
        return items.stream()
                .filter(ExpenseItem::isRebillable)
                .map(ExpenseItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public String getTitle() {
        return title;
    }

    public TripArea getArea() {
        return area;
    }

    public @Nullable String getDestination() {
        return destination;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public @Nullable UUID getTargetId() {
        return targetId;
    }

    public @Nullable String getTargetLabel() {
        return targetLabel;
    }

    public BigDecimal getAllowanceDays() {
        return allowanceDays;
    }

    public BigDecimal getAllowance() {
        return allowance;
    }

    public BigDecimal getTaxable() {
        return taxable;
    }

    public ExpenseStatus getStatus() {
        return status;
    }

    public @Nullable Instant getSubmittedAt() {
        return submittedAt;
    }

    public @Nullable String getDecidedBy() {
        return decidedBy;
    }

    public @Nullable String getReason() {
        return reason;
    }

    public @Nullable LocalDate getReimbursedOn() {
        return reimbursedOn;
    }

    public List<ExpenseItem> getItems() {
        return List.copyOf(items);
    }
}
