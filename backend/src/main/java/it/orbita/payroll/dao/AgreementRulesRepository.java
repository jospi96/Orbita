package it.orbita.payroll.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.AgreementRules;

public interface AgreementRulesRepository extends JpaRepository<AgreementRules, UUID> {

    Optional<AgreementRules> findByAgreementId(UUID agreementId);
}
