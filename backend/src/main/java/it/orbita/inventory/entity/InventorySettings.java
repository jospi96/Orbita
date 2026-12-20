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

    /** Giorni di uscite su cui si calcola la media del riordino. */
    @Column(name = "reorder_period_days", nullable = false)
    private int reorderPeriodDays = 30;

    /** Scorta di sicurezza, in giorni di vendita, aggiunta ai giorni di consegna del fornitore. */
    @Column(name = "safety_days", nullable = false)
    private int safetyDays = 7;

    /** Ultimo numero usato per gli ordini ai fornitori. */
    @Column(name = "purchase_order_counter", nullable = false)
    private int purchaseOrderCounter;

    public int getReorderPeriodDays() {
        return reorderPeriodDays;
    }

    public int getSafetyDays() {
        return safetyDays;
    }

    /** Numero del prossimo ordine al fornitore, es. OF-00012. */
    public String nextPurchaseOrderNumber() {
        purchaseOrderCounter++;
        return "OF-%05d".formatted(purchaseOrderCounter);
    }

    public void updateReorder(int periodDays, int safetyDays) {
        if (periodDays < 1 || periodDays > 365 || safetyDays < 0 || safetyDays > 365) {
            throw new DomainValidationException("Periodo da 1 a 365 giorni, scorta da 0 a 365 giorni");
        }
        this.reorderPeriodDays = periodDays;
        this.safetyDays = safetyDays;
    }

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
