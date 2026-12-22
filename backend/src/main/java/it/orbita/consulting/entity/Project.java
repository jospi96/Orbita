package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.ProjectStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/** Commessa: il lavoro venduto a un'azienda cliente, con chi lo fa e a che tariffa. */
@Entity
@Table(name = "consulting_project")
public class Project extends TenantScopedEntity {

    @Column(nullable = false, length = 20, updatable = false)
    private String number;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    /** Offerta accettata da cui nasce; nulla se creata a mano. */
    @Column(name = "offer_id", updatable = false)
    private @Nullable UUID offerId;

    /** Responsabile di commessa. */
    @Column(name = "manager_id")
    private @Nullable UUID managerId;

    @Column(nullable = false, length = 200)
    private String title;

    /** Numero d'ordine del cliente, da riportare in fattura. */
    @Column(name = "purchase_order", length = 100)
    private @Nullable String purchaseOrder;

    @Column(name = "starts_on")
    private @Nullable LocalDate startsOn;

    @Column(name = "ends_on")
    private @Nullable LocalDate endsOn;

    @Column(length = 2000)
    private @Nullable String notes;

    /** Il cliente conferma le ore prima della fattura. */
    @Column(name = "confirm_hours", nullable = false)
    private boolean confirmHours;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProjectStatus status = ProjectStatus.ACTIVE;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "project_id", nullable = false)
    @OrderBy("position")
    private List<ProjectLine> lines = new ArrayList<>();

    protected Project() {}

    public Project(String number, @Nullable UUID offerId) {
        this.number = number;
        this.offerId = offerId;
    }

    public record Details(
            UUID clientId,
            @Nullable UUID managerId,
            String title,
            @Nullable String purchaseOrder,
            @Nullable LocalDate startsOn,
            @Nullable LocalDate endsOn,
            @Nullable String notes,
            boolean confirmHours) {}

    /**
     * Riga da scrivere.
     *
     * @param id riga gia' presente da modificare; nullo per una nuova
     */
    public record LineChange(@Nullable UUID id, ProjectLine.Terms terms) {}

    public void update(Details details) {
        if (status == ProjectStatus.CLOSED) {
            throw new InvalidStateException(
                    ConsultingErrorCode.PROJECT_CLOSED,
                    "La commessa " + number + " e' chiusa: riaprila per modificarla");
        }
        if (details.startsOn() != null
                && details.endsOn() != null
                && details.endsOn().isBefore(details.startsOn())) {
            throw new DomainValidationException("La fine della commessa non puo' precedere l'inizio");
        }
        clientId = details.clientId();
        managerId = details.managerId();
        title = Strings.requireText(details.title(), "Titolo");
        purchaseOrder = Strings.trimToNull(details.purchaseOrder());
        startsOn = details.startsOn();
        endsOn = details.endsOn();
        notes = Strings.trimToNull(details.notes());
        confirmHours = details.confirmHours();
    }

    /** Sostituisce le righe mantenendo l'id di quelle che restano. */
    public void replaceLines(List<LineChange> changes) {
        Map<UUID, ProjectLine> current =
                lines.stream().collect(Collectors.toMap(ProjectLine::getId, Function.identity()));
        List<ProjectLine> result = new ArrayList<>();
        for (LineChange change : changes) {
            int position = result.size();
            if (change.id() == null) {
                result.add(new ProjectLine(position, change.terms()));
                continue;
            }
            ProjectLine line = current.remove(change.id());
            if (line == null) {
                throw new BusinessRuleException(
                        ConsultingErrorCode.INVALID_PROJECT, "Una riga non fa parte della commessa " + number);
            }
            line.update(position, change.terms());
            result.add(line);
        }
        lines.clear();
        lines.addAll(result);
    }

    public void close() {
        status = ProjectStatus.CLOSED;
    }

    public void reopen() {
        status = ProjectStatus.ACTIVE;
    }

    public BigDecimal total() {
        return lines.stream().map(ProjectLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getNumber() {
        return number;
    }

    public UUID getClientId() {
        return clientId;
    }

    public @Nullable UUID getOfferId() {
        return offerId;
    }

    public @Nullable UUID getManagerId() {
        return managerId;
    }

    public String getTitle() {
        return title;
    }

    public @Nullable String getPurchaseOrder() {
        return purchaseOrder;
    }

    public @Nullable LocalDate getStartsOn() {
        return startsOn;
    }

    public @Nullable LocalDate getEndsOn() {
        return endsOn;
    }

    public @Nullable String getNotes() {
        return notes;
    }

    public boolean isConfirmHours() {
        return confirmHours;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public List<ProjectLine> getLines() {
        return List.copyOf(lines);
    }
}
