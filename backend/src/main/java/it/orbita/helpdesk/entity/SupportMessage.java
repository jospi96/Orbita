package it.orbita.helpdesk.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import it.orbita.shared.util.Strings;

/** Messaggio scambiato in una richiesta di assistenza. */
@Embeddable
public class SupportMessage {

    @Column(name = "from_staff", nullable = false)
    private boolean fromStaff;

    @Column(name = "author_name", nullable = false, length = 201)
    private String authorName;

    @Column(nullable = false, length = 4000)
    private String body;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    protected SupportMessage() {}

    SupportMessage(boolean fromStaff, String authorName, String body, Instant sentAt) {
        this.fromStaff = fromStaff;
        this.authorName = authorName;
        this.body = Strings.requireText(body, "Messaggio");
        this.sentAt = sentAt;
    }

    public boolean isFromStaff() {
        return fromStaff;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getBody() {
        return body;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
