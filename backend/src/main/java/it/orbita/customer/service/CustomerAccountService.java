package it.orbita.customer.service;

import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.customer.dto.CustomerAccountLink;
import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.dto.CustomerProfileRequest;
import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;

/**
 * Account dei clienti dell'azienda corrente, gli stessi nel negozio online e nel salone. Chi e' entrato
 * manda il segreto della sessione, che non ha niente a che vedere con gli accessi dello staff.
 */
public interface CustomerAccountService {

    /** Header con il segreto della sessione. */
    String HEADER = "X-Shop-Account";

    CustomerSession register(CustomerRegisterRequest request, String clientIp);

    CustomerSession login(String email, String password, String clientIp);

    /** Entra con un'identita' Google gia' verificata; al primo accesso crea l'account. */
    CustomerSession enterWithGoogle(
            String subject, String email, @Nullable String firstName, @Nullable String lastName);

    void logout(@Nullable String session);

    Optional<CustomerIdentity> find(@Nullable String session);

    /** Come {@link #find}, ma chi non e' entrato riceve 401. */
    CustomerIdentity require(@Nullable String session);

    Optional<CustomerIdentity> findById(UUID accountId);

    CustomerIdentity update(@Nullable String session, CustomerProfileRequest request);

    /** Link per verificare l'email di un account appena creato. */
    CustomerAccountLink verificationLink(UUID accountId);

    /** Un altro link per verificare l'email, con un limite di richieste; vuoto se e' gia' verificata. */
    Optional<CustomerAccountLink> newVerificationLink(@Nullable String session);

    void verifyEmail(String token);

    /** Link per una nuova password; vuoto se l'email non ha un account. */
    Optional<CustomerAccountLink> passwordResetLink(String email, String clientIp);

    /** Cambia la password con il link ricevuto e chiude le sessioni aperte. */
    void resetPassword(String token, String password);

    /** Cancella sessioni e link scaduti, per tutte le aziende. */
    long deleteExpired();
}
