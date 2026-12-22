package it.orbita.workforce.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.workforce.entity.LaborAgreement;

public interface LaborAgreementRepository extends JpaRepository<LaborAgreement, UUID> {

    List<LaborAgreement> findAllByOrderByNameAsc();

    Optional<LaborAgreement> findByNameIgnoreCase(String name);
}
