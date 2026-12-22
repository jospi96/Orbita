package it.orbita.workforce.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.EquipmentSettings;

public interface EquipmentSettingsRepository extends JpaRepository<EquipmentSettings, UUID> {

    /** La riga dell'azienda corrente: ce n'e' al massimo una. */
    Optional<EquipmentSettings> findFirstByOrderByCreatedAtAsc();
}
