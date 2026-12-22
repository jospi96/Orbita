package it.orbita.workforce.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.WorkCalendar;

public interface WorkCalendarRepository extends JpaRepository<WorkCalendar, UUID> {

    /** La riga dell'azienda corrente: ce n'e' al massimo una. */
    Optional<WorkCalendar> findFirstByOrderByCreatedAtAsc();
}
