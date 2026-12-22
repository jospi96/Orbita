package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import it.orbita.ecommerce.dto.MarketplaceOption;
import it.orbita.ecommerce.dto.MarketplaceOrderCompletion;
import it.orbita.ecommerce.dto.MarketplaceOrderImport;
import it.orbita.ecommerce.dto.OrderArticle;
import it.orbita.ecommerce.dto.OrderManagementResponse;

/**
 * Ordini fatti sui marketplace. Diventano ordini come gli altri, con il loro numero: scaricano il
 * magazzino e, appena pagati e completi, danno una fattura o un corrispettivo.
 */
public interface MarketplaceOrderService {

    /**
     * Registra un ordine nuovo o aggiorna quello gia' registrato: ripetere la stessa chiamata non cambia
     * niente. I dati scritti dall'operatore non si toccano. Va chiamato fuori da una transazione.
     */
    void receive(UUID tenantId, MarketplaceOrderImport sale);

    /** Aggiunge i dati che il marketplace non ha comunicato; se bastano, l'ordine passa alla fatturazione. */
    OrderManagementResponse complete(UUID orderId, MarketplaceOrderCompletion request);

    /**
     * Risolve uno scarico non riuscito.
     *
     * @param unload falso se la merce e' gia' stata sistemata a mano
     */
    OrderManagementResponse resolveStock(UUID orderId, boolean unload);

    /** Prodotti da abbinare a un articolo sconosciuto, per codice o titolo. */
    List<OrderArticle> articles(String text);

    /** I marketplace da cui e' arrivato almeno un ordine. */
    List<MarketplaceOption> marketplaces();

    /** Ordini di un marketplace a cui manca qualcosa. */
    long countToComplete(String marketplace);
}
