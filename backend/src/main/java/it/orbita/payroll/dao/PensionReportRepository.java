package it.orbita.payroll.dao;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.payroll.entity.PensionReport;

public interface PensionReportRepository extends JpaRepository<PensionReport, UUID> {

    Optional<PensionReport> findByFundIdAndFrom(UUID fundId, LocalDate from);

    boolean existsByFundId(UUID fundId);
}
