package it.orbita.consulting.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.ConsultingSettings;

public interface ConsultingSettingsRepository extends JpaRepository<ConsultingSettings, UUID> {

    /** La riga dell'azienda corrente: ce n'e' al massimo una. */
    Optional<ConsultingSettings> findFirstByOrderByCreatedAtAsc();

    // La riga resta bloccata fino a fine transazione: chi arriva insieme aspetta invece di prendere lo
    // stesso numero. "versioned" fa fallire chi salvasse le impostazioni lette prima.

    @Modifying(flushAutomatically = true)
    @Query("update versioned ConsultingSettings s set s.offerCounter = s.offerCounter + 1 where s.tenantId = :tenantId")
    int raiseOfferCounter(@Param("tenantId") UUID tenantId);

    @Query("select s.offerCounter from ConsultingSettings s where s.tenantId = :tenantId")
    long offerCounter(@Param("tenantId") UUID tenantId);

    @Modifying(flushAutomatically = true)
    @Query(
            "update versioned ConsultingSettings s set s.projectCounter = s.projectCounter + 1 where s.tenantId = :tenantId")
    int raiseProjectCounter(@Param("tenantId") UUID tenantId);

    @Query("select s.projectCounter from ConsultingSettings s where s.tenantId = :tenantId")
    long projectCounter(@Param("tenantId") UUID tenantId);
}
