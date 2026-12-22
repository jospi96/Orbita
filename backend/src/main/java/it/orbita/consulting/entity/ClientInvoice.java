package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;

/**
 * Fattura a un'azienda cliente con il lavoro che contiene. Il documento fiscale e' della Fatturazione; una
 * nota di credito libera il lavoro, che si puo' fatturare di nuovo.
 */
@Entity
@Table(name = "consulting_invoice")
public class ClientInvoice extends TenantScopedEntity {

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    /** Documento della Fatturazione. */
    @Column(name = "document_id", nullable = false, updatable = false)
    private UUID documentId;

    @Column(nullable = false, updatable = false, length = 20)
    private String number;

    /** Mese fino a cui si e' fatturato. */
    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    @Column(name = "issued_on", nullable = false, updatable = false)
    private LocalDate issuedOn;

    @Column(name = "due_on", nullable = false, updatable = false)
    private LocalDate dueOn;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal taxable;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "credited_on")
    private @Nullable LocalDate creditedOn;

    @Column(name = "credit_id")
    private @Nullable UUID creditId;

    @Column(name = "credit_number", length = 20)
    private @Nullable String creditNumber;

    @ElementCollection
    @CollectionTable(name = "consulting_invoice_line", joinColumns = @JoinColumn(name = "invoice_id"))
    @OrderColumn(name = "position")
    private List<InvoicedWork> works = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "consulting_invoice_expense", joinColumns = @JoinColumn(name = "invoice_id"))
    @OrderColumn(name = "position")
    private List<InvoicedExpense> expenses = new ArrayList<>();

    protected ClientInvoice() {}

    public ClientInvoice(
            UUID clientId,
            LocalDate month,
            LocalDate dueOn,
            Document document,
            List<InvoicedWork> works,
            List<InvoicedExpense> expenses) {
        this.clientId = clientId;
        this.month = month;
        this.dueOn = dueOn;
        this.documentId = document.id();
        this.number = document.number();
        this.issuedOn = document.issuedOn();
        this.taxable = document.taxable();
        this.total = document.total();
        this.works.addAll(works);
        this.expenses.addAll(expenses);
    }

    /** Dati del documento emesso. */
    public record Document(UUID id, String number, LocalDate issuedOn, BigDecimal taxable, BigDecimal total) {}

    public void requireNotCredited() {
        if (creditedOn != null) {
            throw new InvalidStateException(
                    ConsultingErrorCode.INVOICE_CREDITED, "La fattura " + number + " e' gia' stornata");
        }
    }

    public void credit(Document creditNote) {
        requireNotCredited();
        creditedOn = creditNote.issuedOn();
        creditId = creditNote.id();
        creditNumber = creditNote.number();
    }

    public UUID getClientId() {
        return clientId;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public String getNumber() {
        return number;
    }

    public LocalDate getMonth() {
        return month;
    }

    public LocalDate getIssuedOn() {
        return issuedOn;
    }

    public LocalDate getDueOn() {
        return dueOn;
    }

    public BigDecimal getTaxable() {
        return taxable;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public @Nullable LocalDate getCreditedOn() {
        return creditedOn;
    }

    public @Nullable UUID getCreditId() {
        return creditId;
    }

    public @Nullable String getCreditNumber() {
        return creditNumber;
    }

    public List<InvoicedWork> getWorks() {
        return List.copyOf(works);
    }
}
