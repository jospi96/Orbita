package it.orbita.helpdesk.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.helpdesk.entity.SupportSettings;

public interface SupportSettingsRepository extends JpaRepository<SupportSettings, UUID> {

    /** La riga dell'azienda corrente: ce n'e' al massimo una. */
    Optional<SupportSettings> findFirstByOrderByCreatedAtAsc();
}
