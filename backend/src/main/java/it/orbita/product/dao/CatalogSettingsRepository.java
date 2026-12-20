package it.orbita.product.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.product.entity.CatalogSettings;

/** Al massimo una riga per azienda. */
public interface CatalogSettingsRepository extends JpaRepository<CatalogSettings, UUID> {

    Optional<CatalogSettings> findFirstByOrderByCreatedAtAsc();
}
