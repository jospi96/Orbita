package it.orbita.notification.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import it.orbita.notification.dto.HtmlMail;
import it.orbita.notification.dto.MailOutcome;

/** Email con grafica scritte dagli altri moduli, es. le newsletter. */
public interface HtmlMailService {

    /** Mette l'email in coda nella transazione di chi chiama; parte al prossimo giro di invii. */
    void queue(HtmlMail mail);

    /** Esito delle email per oggetto; chi non ha email non compare. */
    Map<UUID, MailOutcome> outcomes(Collection<UUID> references);
}
