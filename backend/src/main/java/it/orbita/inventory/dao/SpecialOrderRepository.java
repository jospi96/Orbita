package it.orbita.inventory.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.SpecialOrder;
import it.orbita.inventory.model.SpecialOrderStatus;

public interface SpecialOrderRepository extends JpaRepository<SpecialOrder, UUID> {

    boolean existsByReference(String reference);

    List<SpecialOrder> findByStatusOrderByAskedAtAsc(SpecialOrderStatus status);

    /** Quelli gia' ordinati di recente restano visibili, per poter correggere uno sbaglio. */
    List<SpecialOrder> findByStatusAndOrderedAtAfterOrderByOrderedAtDesc(SpecialOrderStatus status, Instant after);

    List<SpecialOrder> findByReferenceAndStatus(String reference, SpecialOrderStatus status);
}
