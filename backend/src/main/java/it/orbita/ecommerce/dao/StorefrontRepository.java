package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.Storefront;

public interface StorefrontRepository extends JpaRepository<Storefront, UUID> {

    List<Storefront> findAllByOrderByNameAsc();

    Optional<Storefront> findByNameIgnoreCase(String name);
}
