package it.orbita.tenant.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.tenant.entity.Tenant;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {

    List<Tenant> findAllByOrderByNameAsc();
}
