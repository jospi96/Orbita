package it.orbita.inventory.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.InventorySettings;

public interface InventorySettingsRepository extends JpaRepository<InventorySettings, UUID> {

    Optional<InventorySettings> findFirstByOrderByCreatedAtAsc();
}
