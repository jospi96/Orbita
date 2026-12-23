package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/**
 * Contratto nazionale come lo applica l'azienda: mensilita', orario, ferie, permessi e minimi per
 * livello. Ogni azienda ha la sua copia e la corregge da sola quando il contratto cambia.
 */
@Entity
@Table(name = "workforce_agreement")
public class LaborAgreement extends TenantScopedEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Embedded
    private Terms terms;

    @Column(name = "expires_on")
    private @Nullable LocalDate expiresOn;

    @Column(length = 1000)
    private @Nullable String notes;

    @ElementCollection
    @CollectionTable(name = "workforce_agreement_minimum", joinColumns = @JoinColumn(name = "agreement_id"))
    @OrderColumn(name = "position")
    private List<AgreementMinimum> minimums = new ArrayList<>();

    /** Ogni quanti mesi matura uno scatto di anzianita'; nullo = nessuno scatto. */
    @Column(name = "seniority_months")
    private @Nullable Integer seniorityMonths;

    @Column(name = "seniority_max_steps")
    private @Nullable Integer seniorityMaxSteps;

    /** Importo mensile di uno scatto per livello. */
    @ElementCollection
    @CollectionTable(name = "workforce_agreement_step", joinColumns = @JoinColumn(name = "agreement_id"))
    @MapKeyColumn(name = "level_code", length = 20)
    @Column(name = "amount", nullable = false, precision = 10, scale = 2)
    private Map<String, BigDecimal> stepAmounts = new HashMap<>();

    protected LaborAgreement() {}

    public LaborAgreement(String name) {
        this.name = Strings.requireText(name, "Nome del contratto");
    }

    public void update(
            String name,
            Terms terms,
            @Nullable LocalDate expiresOn,
            @Nullable String notes,
            List<AgreementMinimum> minimums) {
        this.name = Strings.requireText(name, "Nome del contratto");
        this.terms = terms;
        this.expiresOn = expiresOn;
        this.notes = Strings.trimToNull(notes);
        this.minimums.clear();
        this.minimums.addAll(minimums);
    }

    /** Scatti di anzianita'; senza mesi il contratto non ne prevede. */
    public void seniority(@Nullable Integer everyMonths, @Nullable Integer maxSteps, Map<String, BigDecimal> amounts) {
        seniorityMonths = everyMonths;
        seniorityMaxSteps = maxSteps;
        stepAmounts.clear();
        stepAmounts.putAll(amounts);
    }

    public boolean hasLevel(String level) {
        return minimums.stream().anyMatch(minimum -> minimum.getLevel().equals(level));
    }

    /** Minimo in vigore nel giorno indicato; vuoto se il livello parte piu' avanti. */
    public Optional<AgreementMinimum> minimumOn(String level, LocalDate day) {
        return minimums.stream()
                .filter(minimum -> minimum.getLevel().equals(level))
                .filter(minimum -> !minimum.getValidFrom().isAfter(day))
                .max(Comparator.comparing(AgreementMinimum::getValidFrom));
    }

    /** Prossimo minimo gia' previsto dopo il giorno indicato. */
    public Optional<AgreementMinimum> nextMinimum(String level, LocalDate day) {
        return minimums.stream()
                .filter(minimum -> minimum.getLevel().equals(level))
                .filter(minimum -> minimum.getValidFrom().isAfter(day))
                .min(Comparator.comparing(AgreementMinimum::getValidFrom));
    }

    public String getName() {
        return name;
    }

    public Terms getTerms() {
        return terms;
    }

    public @Nullable LocalDate getExpiresOn() {
        return expiresOn;
    }

    public @Nullable String getNotes() {
        return notes;
    }

    public @Nullable Integer getSeniorityMonths() {
        return seniorityMonths;
    }

    public @Nullable Integer getSeniorityMaxSteps() {
        return seniorityMaxSteps;
    }

    public Map<String, BigDecimal> getStepAmounts() {
        return Map.copyOf(stepAmounts);
    }

    public List<AgreementMinimum> getMinimums() {
        return List.copyOf(minimums);
    }
}
