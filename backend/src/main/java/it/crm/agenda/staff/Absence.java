package it.crm.agenda.staff;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.crm.shared.tenancy.TenantScopedEntity;

/** Assenza o pausa di un operatore (ferie, malattia, permesso, pausa). */
@Entity
@Table(name = "absence")
public class Absence extends TenantScopedEntity {

    public enum Type { HOLIDAY, SICKNESS, PERMIT, BREAK }

    @Column(name = "operator_id", nullable = false)
    private UUID operatorId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type type;

    @Column(nullable = false)
    private boolean approved;

    protected Absence() {
    }

    public Absence(UUID operatorId, Instant startsAt, Instant endsAt, Type type, boolean approved) {
        this.operatorId = operatorId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.type = type;
        this.approved = approved;
    }

    public UUID getOperatorId() { return operatorId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public Type getType() { return type; }
    public boolean isApproved() { return approved; }
}
