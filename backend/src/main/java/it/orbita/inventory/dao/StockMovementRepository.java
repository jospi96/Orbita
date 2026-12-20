package it.orbita.inventory.dao;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.inventory.entity.StockMovement;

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
}
