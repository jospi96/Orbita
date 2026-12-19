package it.orbita.appearance.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.appearance.model.MediaKind;
import it.orbita.shared.entity.BaseEntity;

/** Immagine caricata. Il file sta nello storage ({@code storageKey}); qui restano i metadati. */
@Entity
@Table(name = "media_asset")
public class MediaAsset extends BaseEntity {

    @Column(name = "tenant_id", updatable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private MediaKind kind;

    @Column(name = "content_type", nullable = false, length = 100, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(name = "storage_key", nullable = false, unique = true, length = 200, updatable = false)
    private String storageKey;

    @Column(name = "original_filename", length = 255, updatable = false)
    private String originalFilename;

    protected MediaAsset() {}

    public MediaAsset(
            UUID tenantId, MediaKind kind, String contentType, long sizeBytes, String storageKey, String filename) {
        this.tenantId = tenantId;
        this.kind = kind;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.storageKey = storageKey;
        this.originalFilename = filename;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public MediaKind getKind() {
        return kind;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }
}
