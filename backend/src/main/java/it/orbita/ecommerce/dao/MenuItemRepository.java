package it.orbita.ecommerce.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.MenuItem;

public interface MenuItemRepository extends JpaRepository<MenuItem, UUID> {

    List<MenuItem> findByStorefrontIdOrderByPositionAsc(UUID storefrontId);

    void deleteByStorefrontId(UUID storefrontId);
}
