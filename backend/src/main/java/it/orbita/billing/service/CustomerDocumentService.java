package it.orbita.billing.service;

import java.util.List;
import java.util.UUID;

import it.orbita.billing.dto.BillingFile;
import it.orbita.billing.dto.CustomerDocumentResponse;

/** Documenti dell'ordine che il cliente legge con il link segreto. */
public interface CustomerDocumentService {

    List<CustomerDocumentResponse> list(String domain, String orderToken);

    BillingFile pdf(String domain, String orderToken, UUID documentId);
}
