package it.orbita.inventory.dao;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import it.orbita.inventory.entity.InventorySettings;

public interface InventorySettingsRepository extends JpaRepository<InventorySettings, UUID> {

    Optional<InventorySettings> findFirstByOrderByCreatedAtAsc();

    /** Le impostazioni bloccate fino a fine transazione: due ordini non prendono lo stesso numero. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from InventorySettings s")
    Optional<InventorySettings> lock();
}
