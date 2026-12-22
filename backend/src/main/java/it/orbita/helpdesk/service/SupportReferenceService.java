package it.orbita.helpdesk.service;

import java.util.Optional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.helpdesk.dto.SupportReference;
import it.orbita.helpdesk.model.SupportTopic;

/** La implementa il modulo che ha qualcosa su cui il cliente puo' chiedere assistenza. */
public interface SupportReferenceService {

    SupportTopic topic();

    /** L'elemento indicato dal cliente, solo se e' davvero suo. */
    Optional<SupportReference> find(CustomerIdentity customer, String reference);
}
