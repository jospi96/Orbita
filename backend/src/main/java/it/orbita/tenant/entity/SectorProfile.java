package it.orbita.tenant.entity;

import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.BaseEntity;
import it.orbita.shared.util.Strings;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

/**
 * Template di settore: cosa riceve un salone (o un'officina) appena creato. Il catalogo di partenza
 * lo carica il modulo Agenda; qui stanno i moduli attivati e il template grafico proposto.
 */
@Entity
@Table(name = "sector_profile")
public class SectorProfile extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 50, updatable = false)
    private Sector sector;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(length = 500)
    private String description;

    @Column(name = "default_ui_template", nullable = false, length = 50)
    private String defaultUiTemplate;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sector_profile_module", joinColumns = @JoinColumn(name = "sector_profile_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "module_code", length = 50)
    private Set<ModuleCode> defaultModules = EnumSet.noneOf(ModuleCode.class);

    protected SectorProfile() {}

    public void update(String newDisplayName, String newDescription, String template, Set<ModuleCode> modules) {
        displayName = Strings.requireText(newDisplayName, "Nome del settore");
        description = Strings.trimToNull(newDescription);
        defaultUiTemplate = Strings.requireText(template, "Template");
        defaultModules.clear();
        defaultModules.addAll(ModuleCode.withRequired(modules));
    }

    public Sector getSector() {
        return sector;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public String getDefaultUiTemplate() {
        return defaultUiTemplate;
    }

    public Set<ModuleCode> getDefaultModules() {
        return Set.copyOf(defaultModules);
    }
}
