package it.orbita.ecommerce.dto;

import java.util.List;

import it.orbita.ecommerce.model.DeliveryMethod;

/** Metodo di pagamento attivo, con il supplemento e le consegne con cui si puo' usare. */
public record PaymentOption(
        String code, String name, String description, ShopPrice fee, List<DeliveryMethod> deliveryMethods) {}
