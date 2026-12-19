package it.orbita.agenda.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/**
 * Regole di prenotazione configurabili dall'admin, per tenant ({@code locationId} nullo) o per sede.
 * I valori di default riflettono le decisioni dell'analisi funzionale.
 */
@Entity
@Table(name = "booking_rules")
public class BookingRules extends TenantScopedEntity {

    @Column(name = "location_id")
    private UUID locationId;

    /** Entro quanto il salone puo' rifiutare una prenotazione online. */
    @Column(name = "rejection_window_minutes", nullable = false)
    private int rejectionWindowMinutes = 120;

    /** Online si prenota al massimo fino a 3 ore prima (lo staff puo' sempre inserire). */
    @Column(name = "min_booking_notice_minutes", nullable = false)
    private int minBookingNoticeMinutes = 180;

    /** Online si disdice fino al giorno prima. */
    @Column(name = "min_cancellation_notice_hours", nullable = false)
    private int minCancellationNoticeHours = 24;

    @Column(name = "max_advance_days", nullable = false)
    private int maxAdvanceDays = 90;

    @Column(name = "proposed_operators", nullable = false)
    private int proposedOperators = 3;

    @Column(name = "slot_granularity_minutes", nullable = false)
    private int slotGranularityMinutes = 15;

    /** Dopo N no-show il cliente non puo' piu' prenotare online. */
    @Column(name = "no_show_block_threshold", nullable = false)
    private int noShowBlockThreshold = 2;

    @Column(name = "reconfirmation_days_before", nullable = false)
    private int reconfirmationDaysBefore = 2;

    /** Regole con i valori di default, usate quando il tenant non ne ha configurate. */
    public BookingRules() {}

    /** Regole non salvate con i valori predefiniti decisi dal super admin nei parametri globali. */
    public static BookingRules platformDefaults(
            int rejectionWindowMinutes,
            int minBookingNoticeMinutes,
            int minCancellationNoticeHours,
            int reconfirmationDaysBefore) {
        BookingRules rules = new BookingRules();
        rules.rejectionWindowMinutes = rejectionWindowMinutes;
        rules.minBookingNoticeMinutes = minBookingNoticeMinutes;
        rules.minCancellationNoticeHours = minCancellationNoticeHours;
        rules.reconfirmationDaysBefore = reconfirmationDaysBefore;
        return rules;
    }

    public UUID getLocationId() {
        return locationId;
    }

    public int getRejectionWindowMinutes() {
        return rejectionWindowMinutes;
    }

    public int getMinBookingNoticeMinutes() {
        return minBookingNoticeMinutes;
    }

    public int getMinCancellationNoticeHours() {
        return minCancellationNoticeHours;
    }

    public int getMaxAdvanceDays() {
        return maxAdvanceDays;
    }

    public int getProposedOperators() {
        return proposedOperators;
    }

    public int getSlotGranularityMinutes() {
        return slotGranularityMinutes;
    }

    public int getNoShowBlockThreshold() {
        return noShowBlockThreshold;
    }

    public int getReconfirmationDaysBefore() {
        return reconfirmationDaysBefore;
    }
}
