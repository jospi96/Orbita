package it.orbita.product.entity;

import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.util.Strings;

/** Titolo e descrizione del prodotto in una lingua. */
@Embeddable
public class ProductTranslation {

    @Column(nullable = false, length = 2)
    private String language;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 10000)
    private @Nullable String description;

    protected ProductTranslation() {}

    public ProductTranslation(String language, String title, @Nullable String description) {
        this.language = Strings.requireText(language, "Lingua");
        this.title = Strings.requireText(title, "Titolo");
        this.description = Strings.trimToNull(description);
    }

    public String getLanguage() {
        return language;
    }

    public String getTitle() {
        return title;
    }

    public @Nullable String getDescription() {
        return description;
    }

    /** Valore: due traduzioni sono uguali se coincidono in tutti i campi (serve al Set di Hibernate). */
    @Override
    public boolean equals(Object other) {
        return other instanceof ProductTranslation that
                && language.equals(that.language)
                && title.equals(that.title)
                && Objects.equals(description, that.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(language, title, description);
    }
}
