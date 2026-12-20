package it.orbita.extension.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.extension.entity.TenantExtension;

/** Estensioni configurate dall'azienda corrente (filtro del tenant automatico). */
public interface TenantExtensionRepository extends JpaRepository<TenantExtension, UUID> {

    Optional<TenantExtension> findByCode(String code);

    List<TenantExtension> findAllByOrderByCodeAsc();
}
