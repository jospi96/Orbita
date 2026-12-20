package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.SupplierItem;

public interface SupplierItemRepository extends JpaRepository<SupplierItem, UUID> {

    List<SupplierItem> findBySupplierId(UUID supplierId);

    List<SupplierItem> findByVariantId(UUID variantId);

    List<SupplierItem> findByVariantIdIn(Collection<UUID> variantIds);

    Optional<SupplierItem> findBySupplierIdAndVariantId(UUID supplierId, UUID variantId);
}
