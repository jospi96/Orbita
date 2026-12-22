package it.orbita.ecommerce.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.ecommerce.entity.ShopReturn;
import it.orbita.ecommerce.model.ReturnStatus;

public interface ShopReturnRepository extends JpaRepository<ShopReturn, UUID> {

    List<ShopReturn> findByOrderIdOrderByRequestedAtAsc(UUID orderId);

    List<ShopReturn> findByOrderIdInAndStatusIn(Collection<UUID> orderIds, Collection<ReturnStatus> statuses);

    @Query("select r from ShopReturn r where :status is null or r.status = :status order by r.requestedAt desc")
    Page<ShopReturn> search(@Param("status") @Nullable ReturnStatus status, Pageable pageable);
}
