package it.orbita.agenda.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.agenda.entity.Operator;

/** Operatori del salone, ordinati per priorita' di proposta e nome. */
public interface OperatorRepository extends JpaRepository<Operator, UUID> {

    List<Operator> findByActiveTrueOrderByPriorityAscDisplayNameAsc();

    List<Operator> findAllByOrderByPriorityAscDisplayNameAsc();

    List<Operator> findByUserId(UUID userId);

    /** Blocca la riga dell'operatore: serializza le prenotazioni concorrenti sulla sua agenda (RF-14). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Operator o where o.id = :id")
    Optional<Operator> findByIdForUpdate(@Param("id") UUID id);
}
