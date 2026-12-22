package it.orbita.consulting.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.consulting.entity.ClientCompany;

public interface ClientCompanyRepository extends JpaRepository<ClientCompany, UUID> {

    /** Due fatture insieme allo stesso cliente si mettono in fila. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ClientCompany c where c.id = :id")
    Optional<ClientCompany> lockById(@Param("id") UUID id);

    @Query("select distinct c from ClientCompany c left join fetch c.contacts order by c.name")
    List<ClientCompany> findAllWithContacts();

    List<ClientCompany> findByVatId(String vatId);
}
