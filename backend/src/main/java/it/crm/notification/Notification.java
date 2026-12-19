package it.crm.notification;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import it.crm.customer.ContactChannel;

/**
 * Notifica programmata. Volutamente NON tenant-scoped via Hibernate: il dispatcher la elabora
 * per tutti i tenant, quindi il tenant_id e' una colonna esplicita.
 */
@Entity
@Table(name = "notification")
public class Notification {

    public enum Status { PENDING, SENT, FAILED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "customer_id", nullable = false)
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
    private Status status = Status.PENDING;

    @Column(length = 1000)
    private String error;

    protected Notification() {
    }

    public Notification(UUID tenantId, UUID customerId, UUID appointmentId, ContactChannel channel,
            NotificationTemplate template, Instant scheduledAt) {
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.appointmentId = appointmentId;
        this.channel = channel;
        this.template = template;
        this.scheduledAt = scheduledAt;
    }

    void markSent(Instant at) {
        status = Status.SENT;
        sentAt = at;
    }

    void markFailed(String message) {
        status = Status.FAILED;
        error = message;
    }

    void cancel() {
        if (status == Status.PENDING) {
            status = Status.CANCELLED;
        }
    }

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public UUID getCustomerId() { return customerId; }
    public UUID getAppointmentId() { return appointmentId; }
    public ContactChannel getChannel() { return channel; }
    public NotificationTemplate getTemplate() { return template; }
    public Instant getScheduledAt() { return scheduledAt; }
    public Instant getSentAt() { return sentAt; }
    public Status getStatus() { return status; }
    public String getError() { return error; }
}
