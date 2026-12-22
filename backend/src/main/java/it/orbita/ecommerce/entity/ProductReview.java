package it.orbita.ecommerce.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ReviewStatus;
import it.orbita.shared.entity.TenantScopedEntity;

/**
 * Recensione di un prodotto scritta da chi lo ha comprato, dalla pagina del suo ordine: una per
 * prodotto e ordine. Codice e titolo del prodotto sono quelli del momento, cosi' la recensione resta
 * leggibile anche se il catalogo cambia.
 */
@Entity
@Table(name = "shop_review")
public class ProductReview extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "product_code", nullable = false, length = 64, updatable = false)
    private String productCode;

    @Column(name = "product_title", nullable = false, length = 200, updatable = false)
    private String productTitle;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_number", nullable = false, length = 20, updatable = false)
    private String orderNumber;

    @Column(nullable = false, length = 100)
    private String author;

    @Column(nullable = false, length = 254, updatable = false)
    private String email;

    @Column(nullable = false)
    private int rating;

    @Column(length = 150)
    private @Nullable String title;

    @Column(length = 2000)
    private @Nullable String body;

    @Column(nullable = false, length = 2, updatable = false)
    private String language;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewStatus status = ReviewStatus.PENDING;

    /** Risposta pubblica dell'azienda. */
    @Column(length = 2000)
    private @Nullable String reply;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "published_at")
    private @Nullable Instant publishedAt;

    /** Mostrata anche tra le opinioni della home. */
    @Column(name = "show_on_home", nullable = false)
    private boolean showOnHome;

    protected ProductReview() {}

    public ProductReview(ShopOrder order, Product product, Text text, Instant now) {
        this.storefrontId = order.getStorefrontId();
        this.orderId = order.getId();
        this.orderNumber = order.getNumber();
        this.email = order.getCustomer().getEmail();
        this.language = order.getLanguage();
        this.productId = product.id();
        this.productCode = product.code();
        this.productTitle = product.title();
        this.author = text.author();
        this.rating = text.rating();
        this.title = text.title();
        this.body = text.body();
        this.submittedAt = now;
    }

    /** Prodotto recensito. */
    public record Product(UUID id, String code, String title) {}

    /** Quello che ha scritto il cliente. */
    public record Text(
            String author,
            int rating,
            @Nullable String title,
            @Nullable String body) {}

    public void publish(Instant now) {
        if (status != ReviewStatus.PUBLISHED) {
            this.status = ReviewStatus.PUBLISHED;
            this.publishedAt = now;
        }
    }

    /** Toglie la recensione dal negozio, home compresa. */
    public void hide(ReviewStatus next) {
        this.status = next;
        this.publishedAt = null;
        this.showOnHome = false;
    }

    public void replyWith(@Nullable String reply) {
        this.reply = reply;
    }

    public void showOnHome(boolean show) {
        this.showOnHome = show && status == ReviewStatus.PUBLISHED && body != null;
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getProductTitle() {
        return productTitle;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getAuthor() {
        return author;
    }

    public String getEmail() {
        return email;
    }

    public int getRating() {
        return rating;
    }

    public @Nullable String getTitle() {
        return title;
    }

    public @Nullable String getBody() {
        return body;
    }

    public String getLanguage() {
        return language;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public @Nullable String getReply() {
        return reply;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public @Nullable Instant getPublishedAt() {
        return publishedAt;
    }

    public boolean isShowOnHome() {
        return showOnHome;
    }
}
