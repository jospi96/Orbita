package it.orbita.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Impostazioni di magazzino dell'azienda. */
@Entity
@Table(name = "inventory_settings")
public class InventorySettings extends TenantScopedEntity {

    public static final int DEFAULT_RESERVATION_MINUTES = 15;
    public static final int MAX_RESERVATION_MINUTES = 240;

    /** Quanto resta bloccata la merce durante il checkout. */
    @Column(name = "reservation_minutes", nullable = false)
    private int reservationMinutes = DEFAULT_RESERVATION_MINUTES;

    /** Se un ordine diviso tra piu' magazzini paga le spedizioni in piu' (il cliente lo vede prima di pagare). */
    @Column(name = "charge_split_shipments", nullable = false)
    private boolean chargeSplitShipments;

    public int getReservationMinutes() {
        return reservationMinutes;
    }

    public boolean isChargeSplitShipments() {
        return chargeSplitShipments;
    }

    public void update(int reservationMinutes, boolean chargeSplitShipments) {
        if (reservationMinutes < 1 || reservationMinutes > MAX_RESERVATION_MINUTES) {
            throw new DomainValidationException(
                    "La prenotazione deve durare da 1 a " + MAX_RESERVATION_MINUTES + " minuti");
        }
        this.reservationMinutes = reservationMinutes;
        this.chargeSplitShipments = chargeSplitShipments;
    }
}
