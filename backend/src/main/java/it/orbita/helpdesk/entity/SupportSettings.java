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

    @Column(name = "assistant_enabled", nullable = false)
    private boolean assistantEnabled = true;

    @Column(name = "assistant_notes", length = 3000)
    private @Nullable String assistantNotes;

    public @Nullable String getStaffEmail() {
        return staffEmail;
    }

    public boolean isAssistantEnabled() {
        return assistantEnabled;
    }

    public @Nullable String getAssistantNotes() {
        return assistantNotes;
    }

    public void updateAssistant(boolean enabled, @Nullable String notes) {
        this.assistantEnabled = enabled;
        this.assistantNotes = notes;
    }

    public void sendTo(@Nullable String email) {
        this.staffEmail = email;
    }
}
