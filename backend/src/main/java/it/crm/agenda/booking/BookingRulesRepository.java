package it.crm.agenda.booking;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRulesRepository extends JpaRepository<BookingRules, UUID> {
    Optional<BookingRules> findByLocationId(UUID locationId);

    Optional<BookingRules> findByLocationIdIsNull();
}
