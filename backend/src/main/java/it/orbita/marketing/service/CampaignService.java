package it.orbita.marketing.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.marketing.dto.CampaignRequest;
import it.orbita.marketing.dto.CampaignResponse;
import it.orbita.marketing.dto.CampaignScheduleRequest;
import it.orbita.marketing.dto.MailPreview;

/** Newsletter: scrittura, anteprima, prova e invio. */
public interface CampaignService {

    /** Insegne dell'azienda che possono scrivere ai loro iscritti. */
    List<StorefrontResponse> storefronts();

    /** Prodotti da mettere in una newsletter: quelli indicati o, senza, i primi che corrispondono al testo. */
    List<ShopProduct> products(UUID storefrontId, List<UUID> ids, String text);

    List<CampaignResponse> list();

    CampaignResponse get(UUID id);

    CampaignResponse create(CampaignRequest request);

    CampaignResponse update(UUID id, CampaignRequest request);

    void delete(UUID id);

    MailPreview preview(CampaignRequest request);

    /** Manda la newsletter a un solo indirizzo, senza contarla. */
    void test(UUID id, String email);

    CampaignResponse schedule(UUID id, CampaignScheduleRequest request);

    CampaignResponse cancel(UUID id);

    /** Mette in coda un blocco di email per ogni newsletter in partenza; restituisce quante. */
    int sendDue();
}
