package it.orbita.appearance.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.appearance.entity.ThemeSettings;

public interface ThemeSettingsRepository extends JpaRepository<ThemeSettings, UUID> {

    Optional<ThemeSettings> findByTenantId(UUID tenantId);

    Optional<ThemeSettings> findByTenantIdIsNull();
}
