package it.orbita.ecommerce.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore del negozio online. */
public enum EcommerceErrorCode implements ErrorCode {
    DUPLICATE_NAME(HttpStatus.CONFLICT),
    DOMAIN_TAKEN(HttpStatus.CONFLICT),
    INVALID_DOMAIN(HttpStatus.UNPROCESSABLE_CONTENT),
    LANGUAGE_NOT_ENABLED(HttpStatus.UNPROCESSABLE_CONTENT),
    CURRENCY_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_MENU(HttpStatus.UNPROCESSABLE_CONTENT),
    PRODUCT_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    INSUFFICIENT_STOCK(HttpStatus.CONFLICT),
    CART_EXPIRED(HttpStatus.GONE),
    CART_EMPTY(HttpStatus.UNPROCESSABLE_CONTENT),
    /** Il carrello e' cambiato dopo l'apertura del checkout: va riaperto. */
    CART_CHANGED(HttpStatus.CONFLICT),
    /** Sono passati i minuti della prenotazione: la merce va prenotata di nuovo. */
    CHECKOUT_EXPIRED(HttpStatus.GONE),
    CHECKOUT_NOT_STARTED(HttpStatus.CONFLICT),
    SHIPPING_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    PICKUP_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    PAYMENT_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_ADDRESS(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_INVOICE_DATA(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_PICKUP_POINT(HttpStatus.UNPROCESSABLE_CONTENT),
    ORDER_STATE(HttpStatus.CONFLICT),
    RETURN_STATE(HttpStatus.CONFLICT),
    /** Resi disattivati, fuori tempo o per piu' pezzi di quelli comprati. */
    RETURN_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT),
    REFUND_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_ORDER_STATUS(HttpStatus.UNPROCESSABLE_CONTENT),
    ACCOUNT_EXISTS(HttpStatus.CONFLICT),
    ACCOUNT_DISABLED(HttpStatus.UNPROCESSABLE_CONTENT),
    ACCOUNT_LOGIN_FAILED(HttpStatus.UNAUTHORIZED),
    ACCOUNT_REQUIRED(HttpStatus.UNAUTHORIZED),
    ACCOUNT_LINK_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT),
    ACCOUNT_TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS),
    /** Il provider dei pagamenti non risponde o rifiuta la richiesta. */
    PAYMENT_FAILED(HttpStatus.BAD_GATEWAY),
    INVALID_RETURN_URL(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_VAT_RULE(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_DISCOUNT_CODE(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_DISCOUNT(HttpStatus.UNPROCESSABLE_CONTENT),
    /** Il preventivo non e' in uno stato che permette l'operazione. */
    QUOTE_STATE(HttpStatus.CONFLICT),
    /** L'azienda ha rimandato il preventivo mentre il cliente lo guardava. */
    QUOTE_CHANGED(HttpStatus.CONFLICT),
    QUOTE_EXPIRED(HttpStatus.GONE),
    INVALID_QUOTE(HttpStatus.UNPROCESSABLE_CONTENT),
    /** Recensioni disattivate, ordine non ancora partito o prodotto gia' recensito. */
    REVIEW_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    EcommerceErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "SHOP_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
