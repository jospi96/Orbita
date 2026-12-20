package it.orbita.ecommerce.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Opinione di un cliente per la sezione "Dicono di noi"; senza lingua si mostra in tutte. */
@Entity
@Table(name = "shop_testimonial")
public class Testimonial extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 100)
    private String author;

    @Column(length = 100)
    private @Nullable String role;

    @Column(nullable = false, length = 2000)
    private String body;

    @Column
    private @Nullable Integer rating;

    @Column(length = 2)
    private @Nullable String language;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean active = true;

    protected Testimonial() {}

    public Testimonial(
            UUID storefrontId,
            String author,
            @Nullable String role,
            String body,
            @Nullable Integer rating,
            @Nullable String language,
            int position,
            boolean active) {
        this.storefrontId = storefrontId;
        update(author, role, body, rating, language, position, active);
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getAuthor() {
        return author;
    }

    public @Nullable String getRole() {
        return role;
    }

    public String getBody() {
        return body;
    }

    public @Nullable Integer getRating() {
        return rating;
    }

    public @Nullable String getLanguage() {
        return language;
    }

    public int getPosition() {
        return position;
    }

    public boolean isActive() {
        return active;
    }

    public final void update(
            String author,
            @Nullable String role,
            String body,
            @Nullable Integer rating,
            @Nullable String language,
            int position,
            boolean active) {
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new DomainValidationException("La valutazione va da 1 a 5");
        }
        this.author = Strings.requireText(author, "Autore");
        this.role = Strings.trimToNull(role);
        this.body = Strings.requireText(body, "Testo");
        this.rating = rating;
        this.language = Strings.trimToNull(language);
        this.position = position;
        this.active = active;
    }
}
