package it.orbita.ecommerce.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.QuotePaymentMode;
import it.orbita.shared.entity.TenantScopedEntity;

/** Impostazioni del negozio comuni a tutte le insegne dell'azienda: numerazioni, resi, account e avvisi. */
@Entity
@Table(name = "shop_settings")
public class ShopSettings extends TenantScopedEntity {

    // I contatori li fa avanzare ShopNumberServiceImpl, direttamente sul database.
    @Column(name = "order_counter", nullable = false)
    private long orderCounter;

    @Column(name = "return_counter", nullable = false)
    private long returnCounter;

    @Column(name = "quote_counter", nullable = false)
    private long quoteCounter;

    /** Validita' proposta per i preventivi nuovi. */
    @Column(name = "quote_valid_days", nullable = false)
    private int quoteValidDays = 30;

    @Enumerated(EnumType.STRING)
    @Column(name = "quote_payment_mode", nullable = false, length = 20)
    private QuotePaymentMode quotePaymentMode = QuotePaymentMode.PAY_NOW;

    @Column(name = "returns_enabled", nullable = false)
    private boolean returnsEnabled = true;

    /** Giorni dalla consegna entro cui il cliente puo' chiedere il reso (14 per legge). */
    @Column(name = "return_days", nullable = false)
    private int returnDays = 14;

    /** Minuti dall'acquisto entro cui il cliente annulla da solo un ordine non spedito; zero = mai. */
    @Column(name = "customer_cancel_minutes", nullable = false)
    private int customerCancelMinutes = 60;

    /** Se si rende tutto l'ordine, il rimborso proposto comprende la spedizione pagata. */
    @Column(name = "refund_shipping", nullable = false)
    private boolean refundShipping = true;

    @Column(name = "return_instructions", length = 2000)
    private @Nullable String returnInstructions;

    @Column(name = "accounts_enabled", nullable = false)
    private boolean accountsEnabled = true;

    @Column(name = "google_client_id", length = 200)
    private @Nullable String googleClientId;

    @Column(name = "notify_email", nullable = false)
    private boolean notifyEmail = true;

    @Column(name = "notify_sms", nullable = false)
    private boolean notifySms;

    @Column(name = "notify_whatsapp", nullable = false)
    private boolean notifyWhatsapp;

    @Column(name = "reviews_enabled", nullable = false)
    private boolean reviewsEnabled = true;

    /** Se vero una recensione si vede solo dopo l'approvazione dell'azienda. */
    @Column(name = "reviews_moderated", nullable = false)
    private boolean reviewsModerated = true;

    /** Giorni dopo la consegna in cui invitare il cliente a recensire; nullo = nessun invito. */
    @Column(name = "review_request_days")
    private @Nullable Integer reviewRequestDays;

    public void updateQuotes(int validDays, QuotePaymentMode paymentMode) {
        this.quoteValidDays = validDays;
        this.quotePaymentMode = paymentMode;
    }

    public int getQuoteValidDays() {
        return quoteValidDays;
    }

    public QuotePaymentMode getQuotePaymentMode() {
        return quotePaymentMode;
    }

    public void updateReturns(boolean enabled, int days, boolean refundShipping, @Nullable String instructions) {
        this.returnsEnabled = enabled;
        this.returnDays = days;
        this.refundShipping = refundShipping;
        this.returnInstructions = instructions;
    }

    public void updateAccounts(boolean enabled, @Nullable String googleClientId) {
        this.accountsEnabled = enabled;
        this.googleClientId = googleClientId;
    }

    public void updateChannels(boolean email, boolean sms, boolean whatsapp) {
        this.notifyEmail = email;
        this.notifySms = sms;
        this.notifyWhatsapp = whatsapp;
    }

    public void updateReviews(boolean enabled, boolean moderated, @Nullable Integer requestDays) {
        this.reviewsEnabled = enabled;
        this.reviewsModerated = moderated;
        this.reviewRequestDays = requestDays;
    }

    public boolean isReviewsEnabled() {
        return reviewsEnabled;
    }

    public boolean isReviewsModerated() {
        return reviewsModerated;
    }

    public @Nullable Integer getReviewRequestDays() {
        return reviewRequestDays;
    }

    public void updateCustomerCancel(int minutes) {
        this.customerCancelMinutes = minutes;
    }

    public int getCustomerCancelMinutes() {
        return customerCancelMinutes;
    }

    public boolean isReturnsEnabled() {
        return returnsEnabled;
    }

    public int getReturnDays() {
        return returnDays;
    }

    public boolean isRefundShipping() {
        return refundShipping;
    }

    public @Nullable String getReturnInstructions() {
        return returnInstructions;
    }

    public boolean isAccountsEnabled() {
        return accountsEnabled;
    }

    public @Nullable String getGoogleClientId() {
        return googleClientId;
    }

    public boolean isNotifyEmail() {
        return notifyEmail;
    }

    public boolean isNotifySms() {
        return notifySms;
    }

    public boolean isNotifyWhatsapp() {
        return notifyWhatsapp;
    }
}
