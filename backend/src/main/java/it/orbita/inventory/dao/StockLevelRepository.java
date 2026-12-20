package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.inventory.entity.StockLevel;

public interface StockLevelRepository extends JpaRepository<StockLevel, UUID> {

    Optional<StockLevel> findByWarehouseIdAndVariantId(UUID warehouseId, UUID variantId);

    List<StockLevel> findByVariantIdIn(Collection<UUID> variantIds);

    /** Blocca le giacenze delle varianti fino alla fine della transazione, per non vendere due volte l'ultimo pezzo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockLevel s where s.variantId in :variantIds")
    List<StockLevel> lockByVariantIdIn(@Param("variantIds") Collection<UUID> variantIds);

    @Query("select coalesce(sum(s.onHand), 0) from StockLevel s where s.variantId = :variantId")
    int totalOnHand(@Param("variantId") UUID variantId);

    @Query("select distinct s.variantId from StockLevel s")
    List<UUID> stockedVariantIds();

    boolean existsByWarehouseIdAndOnHandNot(UUID warehouseId, int onHand);
}
