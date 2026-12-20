package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.StorefrontDomain;

public interface StorefrontDomainRepository extends JpaRepository<StorefrontDomain, UUID> {

    List<StorefrontDomain> findByStorefrontIdOrderByDomainAsc(UUID storefrontId);

    Optional<StorefrontDomain> findByDomain(String domain);
}
