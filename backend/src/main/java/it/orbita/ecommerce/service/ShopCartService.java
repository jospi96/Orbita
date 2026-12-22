package it.orbita.ecommerce.service;

import java.util.UUID;

import it.orbita.ecommerce.dto.CartContactRequest;
import it.orbita.ecommerce.dto.CartCreateRequest;
import it.orbita.ecommerce.dto.CartPreferencesRequest;
import it.orbita.ecommerce.dto.ShopCart;

/** Carrello del cliente, anche ospite: lo si ritrova con il suo token fino alla scadenza (60 giorni). */
public interface ShopCartService {

    ShopCart create(String domain, CartCreateRequest request);

    ShopCart get(String domain, String token);

    /** Imposta la quantita' di una variante (zero la toglie); controlla vendibilita' e disponibilita'. */
    ShopCart setLine(String domain, String token, UUID variantId, int quantity);

    ShopCart setPreferences(String domain, String token, CartPreferencesRequest request);

    /** L'ospite lascia (o toglie) l'email a cui ricordargli il carrello, dopo averlo accettato al checkout. */
    void setContact(String domain, String token, CartContactRequest request, String clientIp);

    /** Cancella i carrelli scaduti di tutte le aziende; restituisce quanti ne ha tolti. */
    long deleteExpired();
}
