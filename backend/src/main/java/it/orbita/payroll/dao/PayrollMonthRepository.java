package it.orbita.payroll.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import it.orbita.payroll.entity.PayrollMonth;

public interface PayrollMonthRepository extends JpaRepository<PayrollMonth, UUID> {

    Optional<PayrollMonth> findByMonth(LocalDate month);

    Optional<PayrollMonth> findFirstByOrderByMonthDesc();

    List<PayrollMonth> findByMonthBetweenOrderByMonth(LocalDate from, LocalDate to);

    List<PayrollMonth> findByPublishedAtIsNotNullOrderByMonthDesc();

    @Query("select coalesce(max(m.firstSheet + m.sheets - 1), 0) from PayrollMonth m where m.official = true")
    int lastSheet();
}
