package it.orbita.identity.exception;

import org.springframework.http.HttpStatus;

import it.orbita.shared.exception.ErrorCode;

/** Errori di autenticazione e gestione utenti. */
public enum IdentityErrorCode implements ErrorCode {
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED),
    TENANT_SELECTION_REQUIRED(HttpStatus.CONFLICT),
    NOT_A_MEMBER(HttpStatus.FORBIDDEN),
    EMAIL_ALREADY_USED(HttpStatus.CONFLICT),
    WEAK_PASSWORD(HttpStatus.BAD_REQUEST),
    WRONG_CURRENT_PASSWORD(HttpStatus.BAD_REQUEST),
    /** Nessuno cambia da solo i propri profili o il proprio accesso. */
    SELF_CHANGE(HttpStatus.CONFLICT),
    LAST_ADMIN(HttpStatus.CONFLICT),
    /** Chi gestisce gli utenti non puo' dare, o togliere ad altri, permessi che non ha. */
    PERMISSION_NOT_GRANTABLE(HttpStatus.FORBIDDEN),
    /** L'account serve anche ad altre aziende: lo cambia solo il titolare o il super admin. */
    ACCOUNT_SHARED(HttpStatus.CONFLICT),
    PROFILE_NAME_USED(HttpStatus.CONFLICT),
    PROFILE_IN_USE(HttpStatus.CONFLICT),
    TOO_MANY_LOGIN_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS);

    private final HttpStatus status;

    IdentityErrorCode(HttpStatus status) {
        this.status = status;
    }

    @Override
    public String code() {
        return "IDENTITY_" + name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }
}
