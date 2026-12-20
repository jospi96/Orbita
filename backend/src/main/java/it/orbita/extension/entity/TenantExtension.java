package it.orbita.extension.entity;

import java.util.HashMap;
import java.util.Map;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Stato di un'estensione per un'azienda: attiva o no e con quali parametri. */
@Entity
@Table(name = "tenant_extension")
public class TenantExtension extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String code;

    @Column(nullable = false)
    private boolean enabled;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "tenant_extension_setting", joinColumns = @JoinColumn(name = "tenant_extension_id"))
    @MapKeyColumn(name = "setting_key", length = 100)
    @Column(name = "setting_value", length = 2000)
    private Map<String, String> settings = new HashMap<>();

    protected TenantExtension() {}

    public TenantExtension(String code) {
        this.code = Strings.requireText(code, "Codice dell'estensione");
    }

    public String getCode() {
        return code;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Map<String, String> getSettings() {
        return Map.copyOf(settings);
    }

    /** Sostituisce i parametri: quelli assenti dalla mappa vengono tolti. */
    public void configure(boolean enabled, Map<String, String> settings) {
        this.enabled = enabled;
        this.settings.clear();
        this.settings.putAll(settings);
    }
}
