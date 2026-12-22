package it.orbita.workforce.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.ExpenseSettings;

public interface ExpenseSettingsRepository extends JpaRepository<ExpenseSettings, UUID> {

    Optional<ExpenseSettings> findFirstByOrderByCreatedAtAsc();
}
