package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.PurchaseOrder;
import it.orbita.inventory.model.PurchaseOrderStatus;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {

    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();

    List<PurchaseOrder> findByStatusInOrderByCreatedAtDesc(Collection<PurchaseOrderStatus> statuses);
}
