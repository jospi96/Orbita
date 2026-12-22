package it.orbita.customer.service;

import org.jspecify.annotations.Nullable;

import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;

/**
 * Account del cliente usato fuori dal negozio online, per esempio nel sito del salone: aggiunge a
 * {@link CustomerAccountService} le email con i link che portano all'area cliente dell'azienda.
 */
public interface CustomerAreaService {

    /** Crea l'account e manda il link per verificare l'email. */
    CustomerSession register(CustomerRegisterRequest request, String clientIp);

    /** Manda di nuovo il link per verificare l'email. */
    void sendVerification(@Nullable String session);

    /** Manda il link per una nuova password; non dice se l'email esiste. */
    void requestPasswordReset(String email, String clientIp);
}
