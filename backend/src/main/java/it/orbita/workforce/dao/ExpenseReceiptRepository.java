package it.orbita.workforce.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.workforce.entity.ExpenseReceipt;

public interface ExpenseReceiptRepository extends JpaRepository<ExpenseReceipt, UUID> {

    Optional<ExpenseReceipt> findByItemId(UUID itemId);

    /** Nomi dei file, senza leggerne il contenuto. */
    @Query("select r.itemId as itemId, r.name as name from ExpenseReceipt r where r.itemId in :items")
    List<ReceiptName> names(@Param("items") Collection<UUID> items);

    interface ReceiptName {
        UUID getItemId();

        String getName();
    }
}
