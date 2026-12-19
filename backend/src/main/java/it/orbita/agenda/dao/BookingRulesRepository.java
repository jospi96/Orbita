package it.orbita.agenda.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.BookingRules;

public interface BookingRulesRepository extends JpaRepository<BookingRules, UUID> {

    Optional<BookingRules> findByLocationId(UUID locationId);

    Optional<BookingRules> findByLocationIdIsNull();
}
