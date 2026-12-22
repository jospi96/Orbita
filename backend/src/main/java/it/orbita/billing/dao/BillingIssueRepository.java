package it.orbita.billing.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.billing.entity.BillingIssue;

public interface BillingIssueRepository extends JpaRepository<BillingIssue, UUID> {

    Optional<BillingIssue> findBySourceKey(String sourceKey);

    Optional<BillingIssue> findFirstByOrderIdOrderByCreatedAtAsc(UUID orderId);

    void deleteByOrderId(UUID orderId);

    List<BillingIssue> findAllByOrderByCreatedAtAsc();
}
