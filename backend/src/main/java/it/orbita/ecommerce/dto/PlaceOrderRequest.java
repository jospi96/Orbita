package it.orbita.ecommerce.dto;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DeliveryMethod;

/**
 * Conferma dell'ordine da parte di un ospite. Con la spedizione servono indirizzo e tariffa, con il
 * ritiro il punto di ritiro. La fattura si chiede compilando {@code invoice}. {@code returnUrl} e'
 * la pagina dell'ordine nel negozio, dove torna il cliente dopo aver pagato sul sito del provider.
 */
public record PlaceOrderRequest(
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Nullable @Size(max = 50) String phone,
        @NotNull DeliveryMethod deliveryMethod,
        @Nullable @Valid AddressDto shippingAddress,
        @Nullable UUID shippingRateId,
        @Nullable UUID pickupPointId,
        @NotBlank @Size(max = 60) String paymentMethod,
        @Nullable @Valid InvoiceRequest invoice,
        @Nullable @Size(max = 1000) String note,
        @AssertTrue boolean termsAccepted,
        @Nullable @Size(max = 500) String returnUrl,
        @Nullable @Size(max = 50) String discountCode) {}
