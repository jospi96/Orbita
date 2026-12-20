package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.InventoryItem;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, UUID> {

    Optional<InventoryItem> findByVariantId(UUID variantId);

    List<InventoryItem> findByVariantIdIn(Collection<UUID> variantIds);

    List<InventoryItem> findByReorderThresholdNotNull();

    List<InventoryItem> findByAverageCostNotNull();
}
