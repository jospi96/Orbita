package it.orbita.product.entity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Lingue del catalogo dell'azienda: la predefinita e' sempre tra quelle attive. */
@Entity
@Table(name = "catalog_settings")
public class CatalogSettings extends TenantScopedEntity {

    public static final String FALLBACK_LANGUAGE = "it";

    @Column(name = "default_language", nullable = false, length = 2)
    private String defaultLanguage;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "catalog_language", joinColumns = @JoinColumn(name = "catalog_settings_id"))
    @OrderColumn(name = "position")
    @Column(name = "language", nullable = false, length = 2)
    private List<String> languages = new ArrayList<>();

    protected CatalogSettings() {}

    public CatalogSettings(String defaultLanguage, Set<String> languages) {
        update(defaultLanguage, languages);
    }

    public static CatalogSettings defaults() {
        return new CatalogSettings(FALLBACK_LANGUAGE, Set.of(FALLBACK_LANGUAGE));
    }

    public String getDefaultLanguage() {
        return defaultLanguage;
    }

    public List<String> getLanguages() {
        return List.copyOf(languages);
    }

    public boolean isEnabled(String language) {
        return languages.contains(language);
    }

    /** La lingua predefinita va per prima; le lingue arrivano gia' validate (due lettere minuscole). */
    public void update(String defaultLanguage, Set<String> languages) {
        Set<String> ordered = new LinkedHashSet<>();
        ordered.add(defaultLanguage);
        languages.stream().sorted().forEach(ordered::add);
        this.defaultLanguage = defaultLanguage;
        this.languages.clear();
        this.languages.addAll(ordered);
    }
}
