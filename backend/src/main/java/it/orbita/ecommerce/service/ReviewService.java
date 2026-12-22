package it.orbita.ecommerce.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.OrderReviewsResponse;
import it.orbita.ecommerce.dto.ReviewPageResponse;
import it.orbita.ecommerce.dto.ReviewResponse;
import it.orbita.ecommerce.dto.ReviewSettingsDto;
import it.orbita.ecommerce.dto.ReviewSubmitRequest;
import it.orbita.ecommerce.dto.ReviewUpdateRequest;
import it.orbita.ecommerce.dto.ShopReviewPage;
import it.orbita.ecommerce.model.ReviewStatus;

/** Recensioni dei prodotti: le scrive chi ha comprato, l'azienda le approva e risponde. */
public interface ReviewService {

    /** Recensioni pubblicate di un prodotto; vuote se l'azienda le ha disattivate. */
    ShopReviewPage published(String productCode, int page, int size);

    /** Cosa si puo' recensire di un ordine, letto con il suo link segreto. */
    OrderReviewsResponse ofOrder(String domain, String orderToken);

    OrderReviewsResponse submit(String domain, String orderToken, ReviewSubmitRequest request);

    ReviewPageResponse search(@Nullable ReviewStatus status, int page, int size);

    ReviewResponse update(UUID id, ReviewUpdateRequest request);

    /** Cancella la recensione, es. se il cliente chiede di togliere i suoi dati. */
    void delete(UUID id);

    ReviewSettingsDto settings();

    ReviewSettingsDto updateSettings(ReviewSettingsDto request);

    /** Invita a recensire i clienti degli ordini consegnati da abbastanza giorni, in tutte le aziende. */
    int requestDue();
}
