package it.orbita.consulting.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.Offer;

public interface OfferRepository extends JpaRepository<Offer, UUID> {

    @Query("select distinct o from Offer o left join fetch o.lines order by o.number desc")
    List<Offer> findAllWithLines();

    /** Offerta da modificare o a cui rispondere: due risposte insieme si mettono in fila. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Offer o where o.id = :id")
    Optional<Offer> lockById(@Param("id") UUID id);

    /** Righe [azienda, offerta] del link segreto. Da usare senza filtro sul tenant. */
    @Query("select o.tenantId, o.id from Offer o where o.token = :token")
    List<Object[]> locate(@Param("token") String token);
}
