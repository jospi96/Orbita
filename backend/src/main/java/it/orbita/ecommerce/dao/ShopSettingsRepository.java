package it.orbita.ecommerce.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.ShopSettings;

public interface ShopSettingsRepository extends JpaRepository<ShopSettings, UUID> {

    Optional<ShopSettings> findFirstByOrderByCreatedAtAsc();
}
