package it.orbita.payroll.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import it.orbita.payroll.entity.PayEntry;

public interface PayEntryRepository extends JpaRepository<PayEntry, UUID> {

    @Query("select e from PayEntry e join fetch e.item where e.month = :month order by e.createdAt")
    List<PayEntry> ofMonth(LocalDate month);

    List<PayEntry> findByCorrectedMonth(LocalDate month);

    boolean existsByItemId(UUID itemId);
}
