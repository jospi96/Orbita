package it.orbita.ecommerce.service;

import java.util.List;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.dto.ShopAccountLoginRequest;
import it.orbita.ecommerce.dto.ShopAccountRegisterRequest;
import it.orbita.ecommerce.dto.ShopAccountResponse;
import it.orbita.ecommerce.dto.ShopAccountSessionResponse;
import it.orbita.ecommerce.dto.ShopAccountUpdateRequest;
import it.orbita.ecommerce.dto.ShopGoogleLoginRequest;
import it.orbita.ecommerce.dto.ShopPasswordChangeRequest;

/**
 * Account dei clienti del negozio. Le chiamate di chi e' gia' entrato portano il segreto della
 * sessione, che non ha niente a che vedere con gli accessi dello staff.
 */
public interface ShopAccountService {

    ShopAccountSessionResponse register(String domain, ShopAccountRegisterRequest request, String clientIp);

    ShopAccountSessionResponse login(String domain, ShopAccountLoginRequest request, String clientIp);

    /** Entra con Google; al primo accesso crea l'account. */
    ShopAccountSessionResponse google(String domain, ShopGoogleLoginRequest request);

    void logout(@Nullable String session);

    ShopAccountResponse me(@Nullable String session);

    ShopAccountResponse update(@Nullable String session, ShopAccountUpdateRequest request);

    /** Ordini dell'account; se l'email e' verificata anche quelli fatti prima da ospite. */
    List<AccountOrderResponse> orders(@Nullable String session);

    /** Manda di nuovo il link per verificare l'email. */
    void sendVerification(String domain, @Nullable String session);

    void verifyEmail(String token);

    /** Manda il link per una nuova password; non dice se l'email esiste. */
    void requestPasswordReset(String domain, String email, String clientIp);

    /** Cambia la password con il link ricevuto e chiude le sessioni aperte. */
    void resetPassword(ShopPasswordChangeRequest request);

    /** Cancella sessioni e link scaduti, per tutte le aziende. */
    long deleteExpired();
}
