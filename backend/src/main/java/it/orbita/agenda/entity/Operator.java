package it.orbita.agenda.entity;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Operatore che eroga servizi. Puo' lavorare in piu' sedi (staff condiviso) o in una sola.
 * {@code priority} piu' bassa = proposto prima al cliente.
 */
@Entity
@Table(name = "operator")
public class Operator extends TenantScopedEntity {

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    /** Account di accesso collegato (facoltativo: un operatore puo' non usare il gestionale). */
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false)
    private int priority;

    @Column(name = "bookable_online", nullable = false)
    private boolean bookableOnline = true;

    @Column(length = 7)
    private String color;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "operator_location", joinColumns = @JoinColumn(name = "operator_id"))
    @Column(name = "location_id")
    private Set<UUID> locationIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "operator_category", joinColumns = @JoinColumn(name = "operator_id"))
    @Column(name = "category_id")
    private Set<UUID> categoryIds = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "operator_skill", joinColumns = @JoinColumn(name = "operator_id"))
    @Column(name = "skill_id")
    private Set<UUID> skillIds = new HashSet<>();

    protected Operator() {}

    public Operator(String displayName, int priority, Set<UUID> locationIds) {
        this.displayName = Strings.requireText(displayName, "Nome dell'operatore");
        this.priority = priority;
        this.locationIds = new HashSet<>(locationIds);
    }

    /** Dati modificabili dalla schermata di gestione del salone. */
    public void update(
            String newDisplayName,
            int newPriority,
            boolean newBookableOnline,
            boolean newActive,
            Set<UUID> newLocationIds,
            String newColor,
            UUID newUserId) {
        if (newLocationIds.isEmpty()) {
            throw new DomainValidationException("Un operatore deve lavorare in almeno una sede");
        }
        displayName = Strings.requireText(newDisplayName, "Nome dell'operatore");
        priority = newPriority;
        bookableOnline = newBookableOnline;
        active = newActive;
        locationIds.clear();
        locationIds.addAll(newLocationIds);
        color = Strings.trimToNull(newColor);
        userId = newUserId;
    }

    public boolean hasAllSkills(Collection<UUID> required) {
        return skillIds.containsAll(required);
    }

    public boolean worksAt(UUID locationId) {
        return locationIds.contains(locationId);
    }

    /** True se l'operatore puo' erogare i servizi indicati nella sede indicata. */
    public boolean canServe(UUID locationId, Collection<UUID> requiredSkills) {
        return active && worksAt(locationId) && hasAllSkills(requiredSkills);
    }

    public void addSkills(Collection<UUID> skills) {
        skillIds.addAll(skills);
    }

    public void replaceSkills(Collection<UUID> skills) {
        skillIds.clear();
        skillIds.addAll(skills);
    }

    public void addCategory(UUID categoryId) {
        categoryIds.add(categoryId);
    }

    public void changePriority(int newPriority) {
        this.priority = newPriority;
    }

    public String getDisplayName() {
        return displayName;
    }

    public UUID getUserId() {
        return userId;
    }

    public int getPriority() {
        return priority;
    }

    public boolean isBookableOnline() {
        return bookableOnline;
    }

    public String getColor() {
        return color;
    }

    public boolean isActive() {
        return active;
    }

    public Set<UUID> getLocationIds() {
        return Set.copyOf(locationIds);
    }

    public Set<UUID> getCategoryIds() {
        return Set.copyOf(categoryIds);
    }

    public Set<UUID> getSkillIds() {
        return Set.copyOf(skillIds);
    }
}
