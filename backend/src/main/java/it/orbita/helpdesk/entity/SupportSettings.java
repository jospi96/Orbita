package it.orbita.helpdesk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Impostazioni dell'assistenza dell'azienda. */
@Entity
@Table(name = "support_settings")
public class SupportSettings extends TenantScopedEntity {

    @Column(name = "staff_email", length = 200)
    private @Nullable String staffEmail;

    public @Nullable String getStaffEmail() {
        return staffEmail;
    }

    public void sendTo(@Nullable String email) {
        this.staffEmail = email;
    }
}
