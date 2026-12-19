package it.orbita.platform.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.platform.entity.ActivityEntry;

/** Registro attivita': le voci piu' recenti, di tutta la piattaforma o di un salone. */
public interface ActivityEntryRepository extends JpaRepository<ActivityEntry, UUID> {

    List<ActivityEntry> findAllByOrderByOccurredAtDesc(Pageable page);

    List<ActivityEntry> findByTenantIdOrderByOccurredAtDesc(UUID tenantId, Pageable page);
}
