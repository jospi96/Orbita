package it.orbita.agenda.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.agenda.model.AbsenceType;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Assenza o pausa di un operatore (ferie, malattia, permesso, pausa). */
@Entity
@Table(name = "absence")
public class Absence extends TenantScopedEntity {

    @Column(name = "operator_id", nullable = false)
    private UUID operatorId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AbsenceType type;

    @Column(nullable = false)
    private boolean approved;

    protected Absence() {}

    public Absence(UUID operatorId, Instant startsAt, Instant endsAt, AbsenceType type, boolean approved) {
        if (!startsAt.isBefore(endsAt)) {
            throw new DomainValidationException("L'inizio dell'assenza deve precedere la fine");
        }
        this.operatorId = operatorId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.type = type;
        this.approved = approved;
    }

    public void approve() {
        approved = true;
    }

    public UUID getOperatorId() {
        return operatorId;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public AbsenceType getType() {
        return type;
    }

    public boolean isApproved() {
        return approved;
    }
}
