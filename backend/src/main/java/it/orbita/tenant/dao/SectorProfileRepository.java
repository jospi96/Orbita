package it.orbita.tenant.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.tenant.entity.SectorProfile;
import it.orbita.tenant.model.Sector;

/** Template di settore: moduli e template grafico proposti ai nuovi saloni. */
public interface SectorProfileRepository extends JpaRepository<SectorProfile, UUID> {

    Optional<SectorProfile> findBySector(Sector sector);

    List<SectorProfile> findAllByOrderByDisplayNameAsc();
}
