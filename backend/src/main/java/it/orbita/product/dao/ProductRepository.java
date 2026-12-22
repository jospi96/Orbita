package it.orbita.product.dao;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.product.entity.Product;

/** Prodotti; la ricerca del back office usa le {@link ProductSpecifications}. */
public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByCodeIgnoreCase(String code);

    boolean existsByBrandId(UUID brandId);

    /** Toglie una categoria cancellata da tutti i prodotti dell'azienda. */
    @Modifying
    @Query(value = "delete from product_category_link where category_id = :categoryId", nativeQuery = true)
    void unlinkCategory(@Param("categoryId") UUID categoryId);

    @Query("select count(p) > 0 from Product p where :attributeId member of p.attributeIds")
    boolean usesAttribute(@Param("attributeId") UUID attributeId);

    /** Marchi che hanno almeno un prodotto in vendita online. */
    @Query("""
            select distinct p.brandId from Product p
            where p.brandId is not null and p.status = it.orbita.product.model.ProductStatus.PUBLISHED
            """)
    Set<UUID> publishedBrandIds();
}
