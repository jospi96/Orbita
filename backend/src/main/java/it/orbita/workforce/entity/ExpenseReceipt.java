package it.orbita.workforce.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import it.orbita.shared.entity.TenantScopedEntity;

/** Ricevuta di una spesa. Sta a parte per non leggere i file quando servono solo gli importi. */
@Entity
@Table(name = "workforce_expense_receipt")
public class ExpenseReceipt extends TenantScopedEntity {

    @Column(name = "item_id", nullable = false, updatable = false)
    private UUID itemId;

    @Column(name = "file_name", nullable = false, length = 150)
    private String name;

    @Column(name = "media_type", nullable = false, length = 100)
    private String mediaType;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(nullable = false)
    private byte[] content;

    protected ExpenseReceipt() {}

    public ExpenseReceipt(UUID itemId) {
        this.itemId = itemId;
    }

    public void replace(String newName, String newMediaType, byte[] newContent) {
        name = newName;
        mediaType = newMediaType;
        content = newContent;
    }

    public String getName() {
        return name;
    }

    public String getMediaType() {
        return mediaType;
    }

    public byte[] getContent() {
        return content;
    }
}
