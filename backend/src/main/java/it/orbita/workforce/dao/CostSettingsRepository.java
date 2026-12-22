package it.orbita.workforce.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.CostSettings;

public interface CostSettingsRepository extends JpaRepository<CostSettings, UUID> {

    /** La riga dell'azienda corrente: ce n'e' al massimo una. */
    Optional<CostSettings> findFirstByOrderByCreatedAtAsc();
}
