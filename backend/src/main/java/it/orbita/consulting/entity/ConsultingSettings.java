package it.orbita.consulting.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Valori proposti per le offerte nuove e contatori dei numeri. */
@Entity
@Table(name = "consulting_settings")
public class ConsultingSettings extends TenantScopedEntity {

    @Column(name = "offer_valid_days", nullable = false)
    private int offerValidDays = 30;

    /** Indirizzo, partita IVA e contatti stampati in testa alle offerte. */
    @Column(length = 1000)
    private @Nullable String letterhead;

    @Column(name = "offer_terms", length = 4000)
    private @Nullable String offerTerms;

    /** Chi riceve le risposte dei clienti; nullo = gli amministratori. */
    @Column(name = "notification_email", length = 254)
    private @Nullable String notificationEmail;

    /** Ore di una giornata venduta, per confrontare le ore con un budget a giornate. */
    @Column(name = "hours_per_day", nullable = false, precision = 4, scale = 2)
    private BigDecimal hoursPerDay = new BigDecimal("8.00");

    /** Percentuale di budget usata oltre la quale la commessa viene segnalata. */
    @Column(name = "budget_alert_percent", nullable = false)
    private int budgetAlertPercent = 80;

    /** IVA proposta per tutti i clienti che non ne hanno una loro. */
    @Embedded
    private ServiceVat vat = new ServiceVat(new BigDecimal("22.00"), null, null);

    // I contatori li fa avanzare ConsultingNumberServiceImpl, direttamente sul database.
    @Column(name = "offer_counter", nullable = false)
    private long offerCounter;

    @Column(name = "project_counter", nullable = false)
    private long projectCounter;

    public void update(int validDays, @Nullable String letterhead, @Nullable String terms, @Nullable String email) {
        this.offerValidDays = validDays;
        this.letterhead = letterhead;
        this.offerTerms = terms;
        this.notificationEmail = email;
    }

    public void updateHours(BigDecimal newHoursPerDay, int newBudgetAlertPercent) {
        hoursPerDay = newHoursPerDay;
        budgetAlertPercent = newBudgetAlertPercent;
    }

    public void applyVat(ServiceVat newVat) {
        vat = newVat;
    }

    public ServiceVat getVat() {
        return vat;
    }

    public BigDecimal getHoursPerDay() {
        return hoursPerDay;
    }

    public int getBudgetAlertPercent() {
        return budgetAlertPercent;
    }

    public int getOfferValidDays() {
        return offerValidDays;
    }

    public @Nullable String getLetterhead() {
        return letterhead;
    }

    public @Nullable String getOfferTerms() {
        return offerTerms;
    }

    public @Nullable String getNotificationEmail() {
        return notificationEmail;
    }
}
