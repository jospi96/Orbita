package it.orbita.workforce.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.workforce.entity.SoftwareLicense;

public interface SoftwareLicenseRepository extends JpaRepository<SoftwareLicense, UUID> {

    List<SoftwareLicense> findAllByOrderByNameAsc();

    /** Blocca la licenza fino alla fine della transazione, per non dare due volte l'ultimo posto. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from SoftwareLicense l where l.id = :id")
    Optional<SoftwareLicense> lockById(@Param("id") UUID id);
}
