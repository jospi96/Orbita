package it.orbita.platform.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.BaseEntity;

/** Riga del registro attività: chi ha fatto cosa, quando e su quale salone. Non si modifica. */
@Entity
@Table(name = "activity_entry")
public class ActivityEntry extends BaseEntity {

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "actor_name", nullable = false, length = 200, updatable = false)
    private String actorName;

    @Column(name = "tenant_id", updatable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 50, updatable = false)
    private String action;

    @Column(nullable = false, length = 500, updatable = false)
    private String summary;

    protected ActivityEntry() {}

    public ActivityEntry(
            Instant occurredAt, UUID actorId, String actorName, UUID tenantId, String action, String summary) {
        this.occurredAt = occurredAt;
        this.actorId = actorId;
        this.actorName = actorName;
        this.tenantId = tenantId;
        this.action = action;
        this.summary = summary.length() > 500 ? summary.substring(0, 500) : summary;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getActorName() {
        return actorName;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public String getAction() {
        return action;
    }

    public String getSummary() {
        return summary;
    }
}
