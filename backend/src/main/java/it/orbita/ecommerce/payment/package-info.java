/**
 * Metodi di pagamento del checkout. Ognuno e' un'estensione ({@link it.orbita.extension.spi.ExtensionProvider})
 * che l'azienda attiva e configura; il checkout li tratta tutti allo stesso modo tramite
 * {@link it.orbita.ecommerce.payment.PaymentMethod}.
 */
package it.orbita.ecommerce.payment;
