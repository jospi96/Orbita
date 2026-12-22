package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.SerialNumber;
import it.orbita.inventory.model.SerialStatus;

public interface SerialNumberRepository extends JpaRepository<SerialNumber, UUID> {

    List<SerialNumber> findByVariantIdAndSerialIn(UUID variantId, Collection<String> serials);

    List<SerialNumber> findByVariantIdAndWarehouseIdAndStatusOrderByCreatedAtAsc(
            UUID variantId, UUID warehouseId, SerialStatus status);

    /** Pezzi venduti con un riferimento (numero d'ordine). */
    List<SerialNumber> findByReferenceAndStatusOrderBySerialAsc(String reference, SerialStatus status);

    List<SerialNumber> findByVariantIdOrderBySerialAsc(UUID variantId);
}
