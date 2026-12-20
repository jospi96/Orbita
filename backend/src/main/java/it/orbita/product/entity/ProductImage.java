package it.orbita.product.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Foto di un prodotto; se {@code variantId} e' valorizzato la mostra solo quella variante (es. maglia rossa). */
@Entity
@Table(name = "product_image")
public class ProductImage extends TenantScopedEntity {

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "variant_id")
    private @Nullable UUID variantId;

    /** File caricato nel modulo aspetto (immagini). */
    @Column(name = "media_id", nullable = false, updatable = false)
    private UUID mediaId;

    @Column(nullable = false)
    private int position;

    @Column(length = 200)
    private @Nullable String alt;

    protected ProductImage() {}

    public ProductImage(UUID productId, UUID mediaId, @Nullable UUID variantId, int position, @Nullable String alt) {
        this.productId = productId;
        this.mediaId = mediaId;
        update(variantId, position, alt);
    }

    public UUID getProductId() {
        return productId;
    }

    public @Nullable UUID getVariantId() {
        return variantId;
    }

    public UUID getMediaId() {
        return mediaId;
    }

    public int getPosition() {
        return position;
    }

    public @Nullable String getAlt() {
        return alt;
    }

    public void update(@Nullable UUID variantId, int position, @Nullable String alt) {
        this.variantId = variantId;
        this.position = position;
        this.alt = Strings.trimToNull(alt);
    }
}
