package it.orbita.inventory.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.inventory.entity.StockMovement;
import it.orbita.inventory.model.MovementType;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    /** Storico dei movimenti, filtrabile per variante e magazzino (i filtri nulli si ignorano). */
    @Query("""
            select m from StockMovement m
            where (:variantId is null or m.variantId = :variantId)
              and (:warehouseId is null or m.warehouseId = :warehouseId)
            """)
    Page<StockMovement> search(
            @Param("variantId") @Nullable UUID variantId,
            @Param("warehouseId") @Nullable UUID warehouseId,
            Pageable pageable);

    /** Pezzi venduti per variante da {@code since} in poi: righe [variante, pezzi]. */
    @Query("""
            select m.variantId, sum(-m.quantity) from StockMovement m
            where m.type = it.orbita.inventory.model.MovementType.SALE and m.createdAt >= :since
            group by m.variantId
            """)
    List<Object[]> salesSince(@Param("since") Instant since);

    /** Primo movimento e ultima vendita per variante: righe [variante, primo, ultima vendita]. */
    @Query("""
            select m.variantId, min(m.createdAt),
                   max(case when m.type = it.orbita.inventory.model.MovementType.SALE then m.createdAt end)
            from StockMovement m
            group by m.variantId
            """)
    List<Object[]> activity();

    List<StockMovement> findByTypeAndReferenceIn(MovementType type, Collection<String> references);
}
