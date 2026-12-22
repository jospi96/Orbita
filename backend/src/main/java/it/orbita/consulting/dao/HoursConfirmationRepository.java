package it.orbita.consulting.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.HoursConfirmation;

public interface HoursConfirmationRepository extends JpaRepository<HoursConfirmation, UUID> {

    Optional<HoursConfirmation> findByProjectIdAndMonth(UUID projectId, LocalDate month);

    /** Due risposte insieme si mettono in fila. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from HoursConfirmation c where c.id = :id")
    Optional<HoursConfirmation> lockById(@Param("id") UUID id);

    /** Righe [azienda, richiesta] del link segreto. Da usare senza filtro sul tenant. */
    @Query("select c.tenantId, c.id from HoursConfirmation c where c.token = :token")
    List<Object[]> locate(@Param("token") String token);
}
