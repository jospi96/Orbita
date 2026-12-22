package it.orbita.ecommerce.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Collo spedito, con il corriere e il tracking se ci sono. */
@Embeddable
public class OrderParcel {

    @Column(length = 100)
    private @Nullable String carrier;

    @Column(name = "tracking_number", length = 100)
    private @Nullable String trackingNumber;

    @Column(name = "tracking_url", length = 500)
    private @Nullable String trackingUrl;

    @Column(name = "shipped_at", nullable = false)
    private Instant shippedAt;

    protected OrderParcel() {}

    public OrderParcel(
            @Nullable String carrier,
            @Nullable String trackingNumber,
            @Nullable String trackingUrl,
            Instant shippedAt) {
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
        this.trackingUrl = trackingUrl;
        this.shippedAt = shippedAt;
    }

    public @Nullable String getCarrier() {
        return carrier;
    }

    public @Nullable String getTrackingNumber() {
        return trackingNumber;
    }

    public @Nullable String getTrackingUrl() {
        return trackingUrl;
    }

    public Instant getShippedAt() {
        return shippedAt;
    }
}
