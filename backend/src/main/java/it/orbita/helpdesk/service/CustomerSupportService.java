package it.orbita.helpdesk.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.dto.CustomerSupportResponse;
import it.orbita.helpdesk.dto.OpenSupportRequest;

/** Richieste di assistenza dal lato del cliente, che deve essere entrato con il suo account. */
public interface CustomerSupportService {

    List<CustomerSupportResponse> mine(@Nullable String session);

    CustomerSupportResponse open(@Nullable String session, OpenSupportRequest request);

    CustomerSupportResponse write(@Nullable String session, UUID requestId, String message);

    /** Il cliente ha risolto. */
    CustomerSupportResponse close(@Nullable String session, UUID requestId);
}
