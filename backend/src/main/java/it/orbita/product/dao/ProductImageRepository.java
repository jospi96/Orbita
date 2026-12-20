package it.orbita.product.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.product.entity.ProductImage;

public interface ProductImageRepository extends JpaRepository<ProductImage, UUID> {

    List<ProductImage> findByProductIdOrderByPositionAscCreatedAtAsc(UUID productId);

    List<ProductImage> findByProductIdInOrderByPositionAscCreatedAtAsc(Collection<UUID> productIds);
}
