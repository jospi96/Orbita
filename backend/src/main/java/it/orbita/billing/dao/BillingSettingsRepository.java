package it.orbita.billing.dao;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import it.orbita.billing.entity.BillingSettings;

public interface BillingSettingsRepository extends JpaRepository<BillingSettings, UUID> {

    Optional<BillingSettings> findFirstByOrderByCreatedAtAsc();

    /** Le impostazioni bloccate fino a fine transazione: due documenti non prendono lo stesso numero. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from BillingSettings s")
    Optional<BillingSettings> lock();
}
