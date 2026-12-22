package it.orbita.billing.service.impl;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import it.orbita.billing.dao.BillingIssueRepository;
import it.orbita.billing.dto.BillingIssueResponse;
import it.orbita.billing.entity.BillingIssue;
import it.orbita.billing.service.SaleRegistrationService;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;

/**
 * Ogni registrazione ha la sua transazione nell'azienda dell'evento: se fallisce si annulla tutta, numero
 * compreso, e una seconda transazione lascia la segnalazione.
 */
@Service
class SaleRegistrationServiceImpl implements SaleRegistrationService {

    private static final Logger LOG = LoggerFactory.getLogger(SaleRegistrationServiceImpl.class);

    private final SaleLedgerServiceImpl ledger;
    private final BillingIssueRepository issues;
    private final TenantTransactions transactions;

    SaleRegistrationServiceImpl(
            SaleLedgerServiceImpl ledger, BillingIssueRepository issues, TenantTransactions transactions) {
        this.ledger = ledger;
        this.issues = issues;
        this.transactions = transactions;
    }

    @Override
    public void orderPaid(UUID tenantId, UUID orderId, String orderNumber) {
        register(
                tenantId,
                new BillingIssue(DocumentIssuerServiceImpl.orderKey(orderId), orderId, orderNumber, null),
                () -> ledger.sale(orderId));
    }

    @Override
    public void orderRefunded(UUID tenantId, UUID orderId, String orderNumber, UUID refundId) {
        register(
                tenantId,
                new BillingIssue(DocumentIssuerServiceImpl.refundKey(refundId), orderId, orderNumber, refundId),
                () -> ledger.refund(orderId, refundId));
    }

    private void register(UUID tenantId, BillingIssue problem, Runnable action) {
        try {
            transactions.inTenant(tenantId, () -> {
                action.run();
                issues.findBySourceKey(problem.getSourceKey()).ifPresent(issues::delete);
                return null;
            });
        } catch (OrbitaException e) {
            LOG.warn("Ordine {} senza documento fiscale: {}", problem.getOrderNumber(), e.getMessage());
            transactions.inTenant(tenantId, () -> {
                BillingIssue issue =
                        issues.findBySourceKey(problem.getSourceKey()).orElse(problem);
                issue.describe(e.getMessage());
                return issues.save(issue).getId();
            });
        }
    }

    @Override
    public List<BillingIssueResponse> issues() {
        return issues.findAllByOrderByCreatedAtAsc().stream()
                .map(issue -> new BillingIssueResponse(
                        issue.getId(),
                        issue.getOrderId(),
                        issue.getOrderNumber(),
                        issue.getRefundId() != null,
                        issue.getMessage(),
                        issue.getCreatedAt()))
                .toList();
    }

    @Override
    public List<BillingIssueResponse> retry(UUID issueId) {
        BillingIssue issue =
                issues.findById(issueId).orElseThrow(() -> new ResourceNotFoundException("Segnalazione", issueId));
        UUID tenantId = TenantContext.require();
        if (issue.getRefundId() == null) {
            orderPaid(tenantId, issue.getOrderId(), issue.getOrderNumber());
        } else {
            orderRefunded(tenantId, issue.getOrderId(), issue.getOrderNumber(), issue.getRefundId());
        }
        return issues();
    }
}
