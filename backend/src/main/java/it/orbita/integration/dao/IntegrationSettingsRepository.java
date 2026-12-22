package it.orbita.integration.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.integration.entity.IntegrationSettings;

public interface IntegrationSettingsRepository extends JpaRepository<IntegrationSettings, UUID> {

    /** Una riga per azienda. */
    Optional<IntegrationSettings> findFirstByOrderByCreatedAtAsc();
}
