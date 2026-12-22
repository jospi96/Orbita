package it.orbita.product.dao;

import java.util.Locale;
import java.util.UUID;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.jpa.domain.Specification;

import it.orbita.product.entity.Brand;
import it.orbita.product.entity.Product;
import it.orbita.product.entity.ProductTranslation;
import it.orbita.product.model.ProductStatus;

/** Filtri della ricerca prodotti, combinabili: si aggiungono solo quelli valorizzati. */
public final class ProductSpecifications {

    private ProductSpecifications() {}

    public static Specification<Product> hasStatus(ProductStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Product> inCategory(UUID categoryId) {
        return (root, query, cb) -> {
            Subquery<UUID> sub = query.subquery(UUID.class);
            Root<Product> inner = sub.from(Product.class);
            Join<Product, UUID> category = inner.join("categoryIds");
            sub.select(inner.get("id")).where(cb.equal(inner, root), cb.equal(category, categoryId));
            return cb.exists(sub);
        };
    }

    /** Codice o titolo (in qualsiasi lingua) che contiene il testo, senza distinzione di maiuscole. */
    public static Specification<Product> matches(String text) {
        String pattern = containing(text);
        return (root, query, cb) -> {
            Subquery<UUID> sub = query.subquery(UUID.class);
            Root<Product> inner = sub.from(Product.class);
            Join<Product, ProductTranslation> translation = inner.join("translations");
            sub.select(inner.get("id"))
                    .where(cb.equal(inner, root), cb.like(cb.lower(translation.get("title")), pattern, '\\'));
            return cb.or(cb.like(cb.lower(root.get("code")), pattern, '\\'), cb.exists(sub));
        };
    }

    /** Nome del marchio che contiene il testo, senza distinzione di maiuscole. */
    public static Specification<Product> brandMatches(String text) {
        String pattern = containing(text);
        return (root, query, cb) -> {
            Subquery<UUID> sub = query.subquery(UUID.class);
            Root<Brand> brand = sub.from(Brand.class);
            sub.select(brand.get("id"))
                    .where(
                            cb.equal(brand.get("id"), root.get("brandId")),
                            cb.like(cb.lower(brand.get("name")), pattern, '\\'));
            return cb.exists(sub);
        };
    }

    /** Prodotti in almeno una delle categorie indicate. */
    public static Specification<Product> inAnyCategory(java.util.Collection<UUID> categoryIds) {
        return (root, query, cb) -> {
            Subquery<UUID> sub = query.subquery(UUID.class);
            Root<Product> inner = sub.from(Product.class);
            Join<Product, UUID> category = inner.join("categoryIds");
            sub.select(inner.get("id")).where(cb.equal(inner, root), category.in(categoryIds));
            return cb.exists(sub);
        };
    }

    private static String containing(String text) {
        return "%" + text.toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
