package it.orbita.ecommerce.entity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.MenuItemType;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Voce del menu di un'insegna, con l'etichetta in ogni lingua; {@code parentId} nullo per il primo livello. */
@Entity
@Table(name = "shop_menu_item")
public class MenuItem extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(name = "parent_id")
    private @Nullable UUID parentId;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MenuItemType type;

    /** Categoria o prodotto di destinazione, secondo il tipo. */
    @Column(name = "target_id")
    private @Nullable UUID targetId;

    @Column(length = 500)
    private @Nullable String url;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_menu_label", joinColumns = @JoinColumn(name = "menu_item_id"))
    @MapKeyColumn(name = "language", length = 2)
    @Column(name = "label", nullable = false, length = 100)
    private Map<String, String> labels = new LinkedHashMap<>();

    protected MenuItem() {}

    public MenuItem(
            UUID storefrontId,
            @Nullable UUID parentId,
            int position,
            MenuItemType type,
            @Nullable UUID targetId,
            @Nullable String url,
            Map<String, String> labels) {
        this.storefrontId = storefrontId;
        this.parentId = parentId;
        this.position = position;
        this.type = type;
        this.targetId = targetId;
        this.url = Strings.trimToNull(url);
        labels.forEach((language, label) -> this.labels.put(language, Strings.requireText(label, "Etichetta")));
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public @Nullable UUID getParentId() {
        return parentId;
    }

    public int getPosition() {
        return position;
    }

    public MenuItemType getType() {
        return type;
    }

    public @Nullable UUID getTargetId() {
        return targetId;
    }

    public @Nullable String getUrl() {
        return url;
    }

    public Map<String, String> getLabels() {
        return Map.copyOf(labels);
    }

    /** Il genitore si assegna dopo aver salvato la voce padre (la voce si crea prima senza figli). */
    public void moveUnder(@Nullable UUID parentId) {
        this.parentId = parentId;
    }
}
