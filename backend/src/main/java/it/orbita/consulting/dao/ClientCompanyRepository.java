package it.orbita.consulting.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import it.orbita.consulting.entity.ClientCompany;

public interface ClientCompanyRepository extends JpaRepository<ClientCompany, UUID> {

    @Query("select distinct c from ClientCompany c left join fetch c.contacts order by c.name")
    List<ClientCompany> findAllWithContacts();

    List<ClientCompany> findByVatId(String vatId);
}
