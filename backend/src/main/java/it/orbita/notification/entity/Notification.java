package it.orbita.notification.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.customer.model.ContactChannel;
import it.orbita.notification.model.NotificationStatus;
import it.orbita.notification.model.NotificationTemplate;
import it.orbita.shared.entity.BaseEntity;

/**
 * Notifica programmata. Volutamente NON tenant-scoped via Hibernate: il dispatcher la elabora per
 * tutti i tenant, quindi {@code tenant_id} e' una colonna esplicita.
 */
@Entity
@Table(name = "notification")
public class Notification extends BaseEntity {

    private static final int MAX_ERROR_LENGTH = 1000;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    /** Nullo per i messaggi diretti, che portano il destinatario con se'. */
    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContactChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private NotificationTemplate template;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status = NotificationStatus.PENDING;

    @Column(length = MAX_ERROR_LENGTH)
    private String error;

    /** Oggetto a cui si riferisce un messaggio diretto, es. l'ordine del negozio. */
    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "recipient_name", length = 200)
    private String recipientName;

    @Column(name = "recipient_email", length = 254)
    private String recipientEmail;

    @Column(name = "recipient_phone", length = 50)
    private String recipientPhone;

    @Column(length = 200)
    private String subject;

    @Column(length = 20000)
    private String body;

    /** Versione HTML dell'email; come l'allegato resta solo fino all'invio. */
    @Column(length = 200_000)
    private @Nullable String html;

    /** Indirizzo per la disiscrizione in un clic, scritto nelle intestazioni dell'email. */
    @Column(name = "unsubscribe_url", length = 500)
    private @Nullable String unsubscribeUrl;

    @Embedded
    private @Nullable Attachment attachment;

    protected Notification() {}

    /** Messaggio diretto, gia' scritto, per un destinatario che puo' non essere in anagrafica. */
    public static Notification direct(
            UUID tenantId,
            UUID referenceId,
            ContactChannel channel,
            Recipient recipient,
            String subject,
            String body,
            Instant scheduledAt) {
        Notification notification =
                new Notification(tenantId, null, null, channel, NotificationTemplate.DIRECT_MESSAGE, scheduledAt);
        notification.referenceId = referenceId;
        notification.recipientName = recipient.name();
        notification.recipientEmail = recipient.email();
        notification.recipientPhone = recipient.phone();
        notification.subject = subject;
        notification.body = body;
        return notification;
    }

    /** Il file resta solo fino all'invio, poi non serve piu'. */
    public void attach(Attachment file) {
        this.attachment = file;
    }

    /** Aggiunge la versione HTML e, per le email commerciali, l'indirizzo di disiscrizione. */
    public void useHtml(String content, @Nullable String unsubscribe) {
        this.html = content;
        this.unsubscribeUrl = unsubscribe;
    }

    /** Destinatario di un messaggio diretto. */
    public record Recipient(
            String name, @Nullable String email, @Nullable String phone) {}

    public Notification(
            UUID tenantId,
            UUID customerId,
            UUID appointmentId,
            ContactChannel channel,
            NotificationTemplate template,
            Instant scheduledAt) {
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.appointmentId = appointmentId;
        this.channel = channel;
        this.template = template;
        this.scheduledAt = scheduledAt;
    }

    public void markSent(Instant at) {
        status = NotificationStatus.SENT;
        sentAt = at;
        forgetContent();
    }

    public void markFailed(String message) {
        status = NotificationStatus.FAILED;
        forgetContent();
        error = message == null || message.length() <= MAX_ERROR_LENGTH
                ? message
                : message.substring(0, MAX_ERROR_LENGTH);
    }

    /** File e HTML pesano: dopo l'invio non servono piu'. */
    private void forgetContent() {
        attachment = null;
        if (html != null) {
            html = null;
            body = null;
        }
    }

    /** Annulla la notifica se non e' ancora stata inviata. */
    public void cancel() {
        if (status == NotificationStatus.PENDING) {
            status = NotificationStatus.CANCELLED;
        }
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public @Nullable Attachment getAttachment() {
        return attachment;
    }

    public @Nullable String getHtml() {
        return html;
    }

    public @Nullable String getUnsubscribeUrl() {
        return unsubscribeUrl;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public Recipient getRecipient() {
        return new Recipient(recipientName, recipientEmail, recipientPhone);
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public ContactChannel getChannel() {
        return channel;
    }

    public NotificationTemplate getTemplate() {
        return template;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }
}
