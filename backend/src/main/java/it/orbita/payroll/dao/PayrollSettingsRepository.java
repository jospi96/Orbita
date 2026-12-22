package it.orbita.payroll.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.PayrollSettings;

public interface PayrollSettingsRepository extends JpaRepository<PayrollSettings, UUID> {

    Optional<PayrollSettings> findFirstByOrderByCreatedAtAsc();
}
