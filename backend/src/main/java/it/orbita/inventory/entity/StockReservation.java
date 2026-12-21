package it.orbita.inventory.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.inventory.model.ReservationStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Merce bloccata per un checkout fino alla scadenza, poi confermata (venduta) o rilasciata. */
@Entity
@Table(name = "inventory_reservation")
public class StockReservation extends TenantScopedEntity {

    /** Chi ha prenotato, es. il carrello o l'ordine. */
    @Column(nullable = false, length = 100)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.ACTIVE;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inventory_reservation_line", joinColumns = @JoinColumn(name = "reservation_id"))
    @OrderColumn(name = "position")
    private List<ReservationLine> lines = new ArrayList<>();

    protected StockReservation() {}

    public StockReservation(String reference, Instant expiresAt, List<ReservationLine> lines) {
        this.reference = Strings.requireText(reference, "Riferimento della prenotazione");
        this.expiresAt = expiresAt;
        this.lines.addAll(lines);
    }

    public String getReference() {
        return reference;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public List<ReservationLine> getLines() {
        return List.copyOf(lines);
    }

    /** Vero se blocca ancora la merce in questo istante. */
    public boolean isHolding(Instant now) {
        return status == ReservationStatus.ACTIVE && expiresAt.isAfter(now);
    }

    public void confirm() {
        status = ReservationStatus.CONFIRMED;
    }

    public void extendTo(Instant until) {
        this.expiresAt = until;
    }

    public void release() {
        status = ReservationStatus.RELEASED;
    }
}
