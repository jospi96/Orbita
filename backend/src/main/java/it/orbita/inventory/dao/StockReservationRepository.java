package it.orbita.inventory.dao;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.inventory.entity.StockReservation;

public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

    /** Pezzi bloccati da prenotazioni ancora valide: righe [magazzino, variante, quantita']. */
    @Query("""
            select l.warehouseId, l.variantId, sum(l.quantity)
            from StockReservation r join r.lines l
            where r.status = it.orbita.inventory.model.ReservationStatus.ACTIVE
              and r.expiresAt > :now
              and l.warehouseId is not null
              and l.variantId in :variantIds
            group by l.warehouseId, l.variantId
            """)
    List<Object[]> heldQuantities(@Param("variantIds") Collection<UUID> variantIds, @Param("now") Instant now);
}
