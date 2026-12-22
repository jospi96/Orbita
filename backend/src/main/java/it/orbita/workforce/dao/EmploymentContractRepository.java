package it.orbita.workforce.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.EmploymentContract;

public interface EmploymentContractRepository extends JpaRepository<EmploymentContract, UUID> {

    List<EmploymentContract> findByEmployeeIdOrderByStartsOnDesc(UUID employeeId);

    boolean existsByEmployeeId(UUID employeeId);

    List<EmploymentContract> findByAgreementId(UUID agreementId);
}
