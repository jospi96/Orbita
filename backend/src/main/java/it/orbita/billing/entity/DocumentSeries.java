package it.orbita.billing.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.DocumentType;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.BusinessRuleException;

/** Sezionale: numera un tipo di documento, per tutte le insegne o per una sola. */
@Entity
@Table(name = "billing_series")
public class DocumentSeries extends TenantScopedEntity {

    private static final String NUMBER = "{n}";
    private static final String YEAR = "{yyyy}";
    private static final int MAX_NUMBER = 20;
    /** Cifre lasciate libere per il contatore quando si controlla la lunghezza del numero. */
    private static final int COUNTER_DIGITS = 7;

    @Column(nullable = false, length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, updatable = false, length = 20)
    private DocumentType type;

    /** Insegna che usa questa serie; nullo = tutte quelle senza una serie propria. */
    @Column(name = "storefront_id")
    private @Nullable UUID storefrontId;

    /** Forma del numero, es. {@code {n}/{yyyy}} oppure {@code WEB-{n}}. */
    @Column(name = "number_pattern", nullable = false, length = 20)
    private String pattern;

    @Column(name = "yearly_reset", nullable = false)
    private boolean yearlyReset;

    @Column(nullable = false)
    private long counter;

    @Column(name = "counter_year", nullable = false)
    private int counterYear;

    protected DocumentSeries() {}

    public DocumentSeries(String name, DocumentType type, String pattern, int year) {
        this.type = type;
        this.counterYear = year;
        update(name, null, pattern, true);
    }

    public final void update(
            String newName, @Nullable UUID newStorefrontId, String newPattern, boolean newYearlyReset) {
        String longest = newPattern.replace(NUMBER, "0".repeat(COUNTER_DIGITS)).replace(YEAR, "0000");
        if (!newPattern.contains(NUMBER) || longest.length() > MAX_NUMBER || longest.matches(".*[{}].*")) {
            throw new BusinessRuleException(
                    BillingErrorCode.INVALID_SERIES,
                    "Il formato deve contenere {n}, puo' contenere {yyyy} e il numero non deve superare 20 caratteri");
        }
        if (newYearlyReset && !newPattern.contains(YEAR)) {
            throw new BusinessRuleException(
                    BillingErrorCode.INVALID_SERIES,
                    "Se la numerazione riparte ogni anno il formato deve contenere {yyyy}");
        }
        this.name = newName;
        this.storefrontId = newStorefrontId;
        this.pattern = newPattern;
        this.yearlyReset = newYearlyReset;
    }

    /** Riparte da un numero scelto, per continuare la numerazione di un altro programma. */
    public void restartFrom(long nextNumber, int year) {
        this.counter = nextNumber - 1;
        this.counterYear = year;
    }

    /** Prossimo numero, senza buchi: chi chiama tiene bloccate le impostazioni dell'azienda. */
    public String next(int year) {
        this.counter = peek(year);
        this.counterYear = year;
        return format(counter, year);
    }

    /** Il contatore del prossimo documento. */
    public long peek(int year) {
        return yearlyReset && year != counterYear ? 1 : counter + 1;
    }

    public String format(long number, int year) {
        return pattern.replace(NUMBER, Long.toString(number)).replace(YEAR, Integer.toString(year));
    }

    public String getName() {
        return name;
    }

    public DocumentType getType() {
        return type;
    }

    public @Nullable UUID getStorefrontId() {
        return storefrontId;
    }

    public String getPattern() {
        return pattern;
    }

    public boolean isYearlyReset() {
        return yearlyReset;
    }
}
