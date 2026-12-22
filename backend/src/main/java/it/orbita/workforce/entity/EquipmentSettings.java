package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Regole dell'azienda sulle dotazioni e articoli che le persone possono chiedere. */
@Entity
@Table(name = "workforce_equipment_settings")
public class EquipmentSettings extends TenantScopedEntity {

    /** Sopra questa spesa serve anche il via libera dell'amministratore; nullo = mai. */
    @Column(name = "approval_limit", precision = 10, scale = 2)
    private @Nullable BigDecimal approvalLimit = new BigDecimal("500.00");

    /** Giorni prima del rinnovo in cui una licenza si evidenzia. */
    @Column(name = "renewal_notice_days", nullable = false)
    private int renewalNoticeDays = 30;

    @ElementCollection
    @CollectionTable(name = "workforce_equipment_item", joinColumns = @JoinColumn(name = "settings_id"))
    @Column(name = "variant_id", nullable = false)
    private Set<UUID> variantIds = new HashSet<>();

    public void update(@Nullable BigDecimal newApprovalLimit, int newRenewalNoticeDays) {
        approvalLimit = newApprovalLimit;
        renewalNoticeDays = newRenewalNoticeDays;
    }

    public void replaceItems(Collection<UUID> variants) {
        variantIds.retainAll(variants);
        variantIds.addAll(variants);
    }

    public boolean exceedsLimit(@Nullable BigDecimal cost) {
        return approvalLimit != null && cost != null && cost.compareTo(approvalLimit) > 0;
    }

    public @Nullable BigDecimal getApprovalLimit() {
        return approvalLimit;
    }

    public int getRenewalNoticeDays() {
        return renewalNoticeDays;
    }

    public Set<UUID> getVariantIds() {
        return Set.copyOf(variantIds);
    }
}
