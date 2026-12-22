package it.orbita.workforce.dao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.workforce.entity.ExpenseReport;
import it.orbita.workforce.model.ExpenseStatus;

public interface ExpenseReportRepository extends JpaRepository<ExpenseReport, UUID> {

    List<ExpenseReport> findByEmployeeIdOrderByStartsOnDescCreatedAtDesc(UUID employeeId);

    List<ExpenseReport> findByEmployeeIdInAndStatusOrderByStartsOn(Collection<UUID> people, ExpenseStatus status);

    @Query("select r from ExpenseReport r where r.status = it.orbita.workforce.model.ExpenseStatus.APPROVED"
            + " or r.reimbursedOn >= :since order by r.endsOn desc, r.createdAt desc")
    List<ExpenseReport> findPayable(@Param("since") LocalDate since);

    List<ExpenseReport> findByReimbursedOnBetween(LocalDate from, LocalDate to);

    List<ExpenseReport> findByTargetIdInAndStatusInOrderByEndsOn(
            Collection<UUID> targets, Collection<ExpenseStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ExpenseReport r where r.id = :id")
    Optional<ExpenseReport> lockById(@Param("id") UUID id);
}
