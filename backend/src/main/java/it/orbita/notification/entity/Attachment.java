package it.orbita.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** File allegato a un messaggio diretto. */
@Embeddable
public class Attachment {

    @Column(name = "attachment_name", length = 150)
    private String name;

    @Column(name = "attachment_type", length = 100)
    private String mediaType;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "attachment")
    private byte[] content;

    protected Attachment() {}

    public Attachment(String name, String mediaType, byte[] content) {
        this.name = name;
        this.mediaType = mediaType;
        this.content = content;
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
