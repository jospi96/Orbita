package it.orbita.ecommerce.service;

import java.util.UUID;

import it.orbita.ecommerce.dto.RefundRequest;

/** Rimborsi: passano dal provider del pagamento se sa farli, altrimenti si annotano e li fa l'azienda. */
public interface OrderRefundService {

    /** Rimborso libero, senza reso (es. articolo mancante o gesto commerciale). */
    void refund(UUID orderId, RefundRequest request);
}
