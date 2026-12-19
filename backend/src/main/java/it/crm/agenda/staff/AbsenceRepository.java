package it.crm.agenda.staff;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AbsenceRepository extends JpaRepository<Absence, UUID> {
    List<Absence> findByOperatorIdAndApprovedTrueAndStartsAtBeforeAndEndsAtAfter(UUID operatorId, Instant to,
            Instant from);
}
