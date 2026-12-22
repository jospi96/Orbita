package it.orbita.inventory.dao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.inventory.entity.StockLot;

public interface StockLotRepository extends JpaRepository<StockLot, UUID> {

    Optional<StockLot> findByWarehouseIdAndVariantIdAndLotCode(UUID warehouseId, UUID variantId, String lotCode);

    /** Lotti con merce in un magazzino, prima quelli che scadono prima (FEFO), poi i piu' vecchi. */
    @Query("""
            select l from StockLot l
            where l.warehouseId = :warehouseId and l.variantId = :variantId and l.quantity > 0
            order by case when l.expiresOn is null then 1 else 0 end, l.expiresOn, l.createdAt
            """)
    List<StockLot> available(@Param("warehouseId") UUID warehouseId, @Param("variantId") UUID variantId);

    /** Pezzi scaduti delle varianti, che non si possono vendere: righe [magazzino, variante, pezzi]. */
    @Query("""
            select l.warehouseId, l.variantId, sum(l.quantity) from StockLot l
            where l.variantId in :variantIds and l.quantity > 0 and l.expiresOn < :today
            group by l.warehouseId, l.variantId
            """)
    List<Object[]> expiredQuantities(@Param("variantIds") Collection<UUID> variantIds, @Param("today") LocalDate today);

    /** Lotti con merce, filtrabili per variante e per scadenza entro una data. */
    @Query("""
            select l from StockLot l
            where l.quantity > 0
              and (:variantId is null or l.variantId = :variantId)
              and (cast(:before as LocalDate) is null or (l.expiresOn is not null and l.expiresOn <= :before))
            order by case when l.expiresOn is null then 1 else 0 end, l.expiresOn, l.lotCode
            """)
    List<StockLot> search(@Param("variantId") @Nullable UUID variantId, @Param("before") @Nullable LocalDate before);
}
