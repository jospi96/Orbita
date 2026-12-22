package it.orbita.customer.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.dto.IdentifyCustomerRequest;

/** Clienti finali del tenant corrente. */
public interface CustomerService {

    /** Ritrova il cliente per telefono + nome + cognome, o lo crea come ospite. */
    CustomerResponse identify(IdentifyCustomerRequest request);

    CustomerResponse get(UUID id);

    /** Recapiti per le notifiche (usato dal modulo Notifiche). */
    CustomerContact getContact(UUID id);

    /** Recapiti di piu' clienti in una sola query (agenda dello staff). Gli id sconosciuti mancano. */
    List<CustomerContact> getContacts(Collection<UUID> ids);

    /** Clienti in anagrafica con questa email: una persona puo' aver prenotato anche per altri. */
    Set<UUID> idsByEmail(String email);

    /** Registra un no-show e blocca la prenotazione online alla soglia indicata. */
    void recordNoShow(UUID customerId, int blockThreshold);

    /** Riapre la prenotazione online a un cliente bloccato e azzera le sue assenze. */
    CustomerResponse unblockOnlineBooking(UUID customerId);
}
