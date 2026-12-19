package it.crm.agenda.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OperatorRepository extends JpaRepository<Operator, UUID> {

    List<Operator> findByActiveTrueOrderByPriorityAsc();

    /** Blocca la riga dell'operatore: serializza le prenotazioni concorrenti sulla sua agenda (RF-14). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Operator o where o.id = :id")
    Optional<Operator> findByIdForUpdate(UUID id);
}
