package it.orbita.ecommerce.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DeliveryMethod;

/** Scelte del cliente finora, per calcolare spedizione e totale prima di confermare. */
public record CheckoutQuoteRequest(
        @NotNull DeliveryMethod deliveryMethod,
        @Nullable @Pattern(regexp = "[A-Z]{2}") String country,
        @Nullable UUID shippingRateId,
        @Nullable UUID pickupPointId,
        @Nullable @Size(max = 60) String paymentMethod,
        @Nullable @Size(max = 50) String discountCode) {}
