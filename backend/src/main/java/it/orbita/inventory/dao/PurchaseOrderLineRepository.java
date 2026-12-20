package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.PurchaseOrderLine;

public interface PurchaseOrderLineRepository extends JpaRepository<PurchaseOrderLine, UUID> {

    List<PurchaseOrderLine> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    List<PurchaseOrderLine> findByOrderIdIn(Collection<UUID> orderIds);
}
