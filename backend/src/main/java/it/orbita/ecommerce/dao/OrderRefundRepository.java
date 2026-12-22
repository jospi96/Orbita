package it.orbita.ecommerce.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.OrderRefund;

public interface OrderRefundRepository extends JpaRepository<OrderRefund, UUID> {

    List<OrderRefund> findByOrderIdOrderByRefundedAtAsc(UUID orderId);

    List<OrderRefund> findByOrderIdInOrderByRefundedAtAsc(Collection<UUID> orderIds);
}
