package it.orbita.billing.service.impl;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dto.BillingFile;
import it.orbita.billing.dto.CustomerDocumentResponse;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.service.CustomerDocumentService;
import it.orbita.ecommerce.service.CheckoutService;
import it.orbita.shared.exception.ResourceNotFoundException;

/** I documenti scartati non sono emessi: il cliente li vede solo dopo la correzione. */
@Service
@Transactional(readOnly = true)
class CustomerDocumentServiceImpl implements CustomerDocumentService {

    private final CheckoutService checkout;
    private final BillingDocumentRepository documents;

    CustomerDocumentServiceImpl(CheckoutService checkout, BillingDocumentRepository documents) {
        this.checkout = checkout;
        this.documents = documents;
    }

    @Override
    public List<CustomerDocumentResponse> list(String domain, String orderToken) {
        return visible(domain, orderToken)
                .map(document -> new CustomerDocumentResponse(
                        document.getId(),
                        document.getType(),
                        document.getNumber(),
                        document.getIssueDate(),
                        document.getTotal()))
                .toList();
    }

    @Override
    public BillingFile pdf(String domain, String orderToken, UUID documentId) {
        return visible(domain, orderToken)
                .filter(document -> document.getId().equals(documentId))
                .findFirst()
                .map(BillingDocumentServiceImpl::pdf)
                .orElseThrow(() -> new ResourceNotFoundException("Documento", documentId));
    }

    private Stream<BillingDocument> visible(String domain, String orderToken) {
        UUID orderId = checkout.order(domain, orderToken).id();
        return documents.findByOrderIdOrderByCreatedAtAsc(orderId).stream()
                .filter(document -> document.getSdiStatus() != SdiStatus.REJECTED);
    }
}
