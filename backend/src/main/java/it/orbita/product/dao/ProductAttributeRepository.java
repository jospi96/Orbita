package it.orbita.product.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.product.entity.ProductAttribute;

public interface ProductAttributeRepository extends JpaRepository<ProductAttribute, UUID> {

    List<ProductAttribute> findAllByOrderBySortOrderAscNameAsc();

    Optional<ProductAttribute> findByNameIgnoreCase(String name);
}
