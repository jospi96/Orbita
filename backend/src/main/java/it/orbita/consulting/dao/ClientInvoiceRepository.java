package it.orbita.consulting.dao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.ClientInvoice;

public interface ClientInvoiceRepository extends JpaRepository<ClientInvoice, UUID> {

    List<ClientInvoice> findAllByOrderByIssuedOnDescCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ClientInvoice i where i.id = :id")
    Optional<ClientInvoice> lockById(@Param("id") UUID id);

    /** Lavoro gia' fatturato e non stornato. */
    @Query("select w.projectLineId as lineId, w.month as monthOn from ClientInvoice i join i.works w"
            + " where i.creditedOn is null")
    List<Work> invoiced();

    /** Come sopra, per queste righe di commessa. */
    @Query("select w.projectLineId as lineId, w.month as monthOn from ClientInvoice i join i.works w"
            + " where i.creditedOn is null and w.projectLineId in :lines")
    List<Work> invoiced(@Param("lines") Collection<UUID> lines);

    interface Work {
        UUID getLineId();

        @Nullable
        LocalDate getMonthOn();
    }
}
