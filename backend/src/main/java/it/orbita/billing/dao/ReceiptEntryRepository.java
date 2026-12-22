package it.orbita.billing.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.billing.entity.ReceiptEntry;

public interface ReceiptEntryRepository extends JpaRepository<ReceiptEntry, UUID> {

    boolean existsBySourceKey(String sourceKey);

    List<ReceiptEntry> findByOrderIdOrderByCreatedAtAsc(UUID orderId);

    List<ReceiptEntry> findByDateBetweenOrderByDateAscCreatedAtAsc(LocalDate from, LocalDate to);
}
