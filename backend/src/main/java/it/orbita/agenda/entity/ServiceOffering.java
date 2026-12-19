package it.orbita.agenda.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Servizio prenotabile. La durata e' la somma delle fasi e non varia per operatore. */
@Entity
@Table(name = "service_offering")
public class ServiceOffering extends TenantScopedEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "bookable_online", nullable = false)
    private boolean bookableOnline = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_phase", joinColumns = @JoinColumn(name = "service_id"))
    @OrderColumn(name = "position")
    private List<ServicePhase> phases = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_required_skill", joinColumns = @JoinColumn(name = "service_id"))
    @Column(name = "skill_id")
    private Set<UUID> requiredSkillIds = new HashSet<>();

    protected ServiceOffering() {}

    public ServiceOffering(
            String name, UUID categoryId, BigDecimal price, List<ServicePhase> phases, Set<UUID> requiredSkillIds) {
        if (phases == null || phases.isEmpty()) {
            throw new DomainValidationException("Un servizio deve avere almeno una fase");
        }
        if (price == null || price.signum() < 0) {
            throw new DomainValidationException("Il prezzo non puo' essere negativo");
        }
        this.name = Strings.requireText(name, "Nome del servizio");
        this.categoryId = categoryId;
        this.price = price;
        this.phases = new ArrayList<>(phases);
        this.requiredSkillIds = new HashSet<>(requiredSkillIds);
    }

    public int totalDurationMinutes() {
        return phases.stream().mapToInt(ServicePhase::getDurationMinutes).sum();
    }

    public String getName() {
        return name;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isBookableOnline() {
        return bookableOnline;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }

    public List<ServicePhase> getPhases() {
        return List.copyOf(phases);
    }

    public Set<UUID> getRequiredSkillIds() {
        return Set.copyOf(requiredSkillIds);
    }
}
