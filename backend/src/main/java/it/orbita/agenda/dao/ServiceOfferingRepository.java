package it.orbita.agenda.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.agenda.entity.ServiceOffering;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, UUID> {

    List<ServiceOffering> findByActiveTrueOrderBySortOrderAscNameAsc();
}
