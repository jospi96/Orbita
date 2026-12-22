package it.orbita.ecommerce.service;

import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.dto.OrderResponse;

/** Ordini visti e gestiti dal cliente che li ha fatti. */
public interface CustomerOrderService {

    /** Ordini dell'account entrato; se l'email e' verificata anche quelli fatti prima da ospite. */
    List<AccountOrderResponse> ofAccount(@Nullable String session);

    /** Il cliente annulla un ordine non spedito, entro i minuti decisi dall'azienda; l'incassato si rimborsa. */
    OrderResponse cancel(String domain, String orderToken);
}
