package it.orbita.billing.entity;

import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Dati fiscali e regole di fatturazione dell'azienda. Finche' non esistono non si emette nulla. */
@Entity
@Table(name = "billing_settings")
public class BillingSettings extends TenantScopedEntity {

    @Embedded
    private Seller seller;

    /** Registra tra i corrispettivi le vendite senza fattura. */
    @Column(name = "receipts_enabled", nullable = false)
    private boolean receiptsEnabled;

    /** Manda da solo i documenti allo SDI, se c'e' un intermediario attivo. */
    @Column(name = "auto_send", nullable = false)
    private boolean autoSend;

    /** Indica il bollo sui documenti senza IVA sopra 77,47 euro. */
    @Column(name = "stamp_duty", nullable = false)
    private boolean stampDuty;

    /** Codice natura dei prodotti venduti in Italia con aliquota zero. */
    @Column(name = "zero_rate_nature", nullable = false, length = 4)
    private String zeroRateNature;

    @Column(name = "zero_rate_note", length = 100)
    private @Nullable String zeroRateNote;

    /** Conto su cui i clienti pagano le fatture con scadenza. */
    @Column(length = 34)
    private @Nullable String iban;

    /** Progressivo dei file trasmessi: ogni invio ne usa uno nuovo. */
    @Column(name = "transmission_counter", nullable = false)
    private long transmissionCounter;

    protected BillingSettings() {}

    public BillingSettings(Seller seller, Rules rules) {
        update(seller, rules);
    }

    public record Rules(
            boolean receiptsEnabled,
            boolean autoSend,
            boolean stampDuty,
            String zeroRateNature,
            @Nullable String zeroRateNote,
            @Nullable String iban) {}

    public final void update(Seller newSeller, Rules rules) {
        this.seller = newSeller;
        this.receiptsEnabled = rules.receiptsEnabled();
        this.autoSend = rules.autoSend();
        this.stampDuty = rules.stampDuty();
        this.zeroRateNature = rules.zeroRateNature();
        this.zeroRateNote = rules.zeroRateNote();
        this.iban = rules.iban();
    }

    /** Progressivo di cinque caratteri in base 36, come vuole il nome dei file dello SDI. */
    public String nextTransmission() {
        transmissionCounter++;
        String code = Long.toString(transmissionCounter, Character.MAX_RADIX).toUpperCase(Locale.ROOT);
        return "0".repeat(Math.max(0, 5 - code.length())) + code;
    }

    public Seller getSeller() {
        return seller;
    }

    public boolean isReceiptsEnabled() {
        return receiptsEnabled;
    }

    public boolean isAutoSend() {
        return autoSend;
    }

    public boolean isStampDuty() {
        return stampDuty;
    }

    public String getZeroRateNature() {
        return zeroRateNature;
    }

    public @Nullable String getZeroRateNote() {
        return zeroRateNote;
    }

    public @Nullable String getIban() {
        return iban;
    }
}
