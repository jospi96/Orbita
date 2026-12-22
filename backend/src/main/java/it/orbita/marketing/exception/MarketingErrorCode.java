package it.orbita.marketing.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Codici di errore del marketing. */
public enum MarketingErrorCode implements ErrorCode {
    /** Newsletter disattivata o insegna senza un dominio a cui portare i link. */
    NEWSLETTER_NOT_AVAILABLE(HttpStatus.UNPROCESSABLE_CONTENT),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS),
    CAMPAIGN_STATE(HttpStatus.CONFLICT),
    INVALID_CAMPAIGN(HttpStatus.UNPROCESSABLE_CONTENT),
    INVALID_SETTINGS(HttpStatus.UNPROCESSABLE_CONTENT);

    private final HttpStatus status;

    MarketingErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "MARKETING_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
