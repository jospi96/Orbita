package it.orbita.platform.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.platform.entity.PlatformSettings;

public interface PlatformSettingsRepository extends JpaRepository<PlatformSettings, UUID> {

    Optional<PlatformSettings> findFirstByOrderByCreatedAtAsc();
}
