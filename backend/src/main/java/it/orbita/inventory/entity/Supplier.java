package it.orbita.inventory.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Fornitore della merce. */
@Entity
@Table(name = "inventory_supplier")
public class Supplier extends TenantScopedEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 200)
    private @Nullable String email;

    @Column(length = 50)
    private @Nullable String phone;

    @Column(name = "vat_number", length = 30)
    private @Nullable String vatNumber;

    @Column(length = 1000)
    private @Nullable String notes;

    @Column(nullable = false)
    private boolean active = true;

    /** Separatore delle colonne nel file d'ordine: ; , | oppure tabulazione. */
    @Column(name = "order_separator", nullable = false, length = 1)
    private String orderSeparator = ";";

    @Column(name = "order_decimal_comma", nullable = false)
    private boolean orderDecimalComma = true;

    @Column(name = "order_header", nullable = false)
    private boolean orderHeader = true;

    /** Colonne del file d'ordine; vuoto vuol dire formato predefinito. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inventory_supplier_order_column", joinColumns = @JoinColumn(name = "supplier_id"))
    @OrderColumn(name = "position")
    private List<OrderFormatColumn> orderColumns = new ArrayList<>();

    protected Supplier() {}

    public Supplier(String name) {
        this.name = Strings.requireText(name, "Nome del fornitore");
    }

    public String getName() {
        return name;
    }

    public @Nullable String getEmail() {
        return email;
    }

    public @Nullable String getPhone() {
        return phone;
    }

    public @Nullable String getVatNumber() {
        return vatNumber;
    }

    public @Nullable String getNotes() {
        return notes;
    }

    public boolean isActive() {
        return active;
    }

    public String getOrderSeparator() {
        return orderSeparator;
    }

    public boolean isOrderDecimalComma() {
        return orderDecimalComma;
    }

    public boolean isOrderHeader() {
        return orderHeader;
    }

    public List<OrderFormatColumn> getOrderColumns() {
        return List.copyOf(orderColumns);
    }

    public void updateOrderFormat(
            String separator, boolean decimalComma, boolean header, List<OrderFormatColumn> columns) {
        this.orderSeparator = separator;
        this.orderDecimalComma = decimalComma;
        this.orderHeader = header;
        this.orderColumns.clear();
        this.orderColumns.addAll(columns);
    }

    public void update(
            String name,
            @Nullable String email,
            @Nullable String phone,
            @Nullable String vatNumber,
            @Nullable String notes,
            boolean active) {
        this.name = Strings.requireText(name, "Nome del fornitore");
        this.email = Strings.trimToNull(email);
        this.phone = Strings.trimToNull(phone);
        this.vatNumber = Strings.trimToNull(vatNumber);
        this.notes = Strings.trimToNull(notes);
        this.active = active;
    }
}
