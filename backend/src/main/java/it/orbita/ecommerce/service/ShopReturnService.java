package it.orbita.ecommerce.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.RefundRequest;
import it.orbita.ecommerce.dto.ReturnDecisionRequest;
import it.orbita.ecommerce.dto.ReturnOptionsResponse;
import it.orbita.ecommerce.dto.ReturnReceiptRequest;
import it.orbita.ecommerce.dto.ReturnRequest;
import it.orbita.ecommerce.dto.ShopReturnPageResponse;
import it.orbita.ecommerce.dto.ShopReturnResponse;
import it.orbita.ecommerce.model.ReturnStatus;

/** Resi: li chiede il cliente dalla pagina dell'ordine, li decide l'azienda. */
public interface ShopReturnService {

    ReturnOptionsResponse options(String domain, String orderToken);

    ReturnOptionsResponse request(String domain, String orderToken, ReturnRequest request);

    ShopReturnPageResponse search(@Nullable ReturnStatus status, int page, int size);

    ShopReturnResponse decide(UUID id, ReturnDecisionRequest request);

    /** La merce e' rientrata: i pezzi buoni tornano in magazzino. */
    ShopReturnResponse receive(UUID id, ReturnReceiptRequest request);

    ShopReturnResponse refund(UUID id, RefundRequest request);
}
