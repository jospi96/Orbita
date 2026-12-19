package it.orbita.agenda.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.Absence;

public interface AbsenceRepository extends JpaRepository<Absence, UUID> {

    /** Assenze approvate dell'operatore che si sovrappongono a [from, to). */
    List<Absence> findByOperatorIdAndApprovedTrueAndStartsAtBeforeAndEndsAtAfter(
            UUID operatorId, Instant to, Instant from);
}
