package it.orbita.payroll.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.PayProfile;

public interface PayProfileRepository extends JpaRepository<PayProfile, UUID> {

    Optional<PayProfile> findByEmployeeId(UUID employeeId);

    boolean existsByPensionFundId(UUID fundId);
}
