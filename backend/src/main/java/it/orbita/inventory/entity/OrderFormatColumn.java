package it.orbita.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import it.orbita.inventory.model.OrderExportField;

/** Colonna del file d'ordine per un fornitore: il campo e il nome della colonna. */
@Embeddable
public class OrderFormatColumn {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderExportField field;

    @Column(nullable = false, length = 60)
    private String header;

    protected OrderFormatColumn() {}

    public OrderFormatColumn(OrderExportField field, String header) {
        this.field = field;
        this.header = header;
    }

    public OrderExportField getField() {
        return field;
    }

    public String getHeader() {
        return header;
    }
}
