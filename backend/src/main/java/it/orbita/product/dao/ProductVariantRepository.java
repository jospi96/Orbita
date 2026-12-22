package it.orbita.product.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.product.entity.ProductVariant;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

    List<ProductVariant> findByProductIdOrderByCodeAsc(UUID productId);

    List<ProductVariant> findByProductIdIn(Collection<UUID> productIds);

    /** Ricerca per codice variante o per prodotto; {@code all} ignora i filtri. */
    @Query("""
            select v from ProductVariant v
            where :all = true or lower(v.code) like :pattern escape '\\' or v.productId in :productIds
            """)
    Page<ProductVariant> search(
            @Param("all") boolean all,
            @Param("pattern") String pattern,
            @Param("productIds") Collection<UUID> productIds,
            Pageable pageable);

    /** Valori degli attributi usati dalle varianti attive dei prodotti in vendita online. */
    @Query("""
            select distinct value from ProductVariant v join v.valueIds value, Product p
            where p.id = v.productId and v.active = true
              and p.status = it.orbita.product.model.ProductStatus.PUBLISHED
            """)
    Set<UUID> publishedValueIds();

    @Query("select count(v) > 0 from ProductVariant v where :valueId member of v.valueIds")
    boolean usesValue(@Param("valueId") UUID valueId);

    /** Variante con lo stesso codice nello stesso marchio (o senza marchio, se {@code brandId} e' nullo). */
    @Query("""
            select v from ProductVariant v
            where lower(v.code) = lower(:code)
              and ((:brandId is null and v.brandId is null) or v.brandId = :brandId)
            """)
    Optional<ProductVariant> findByBrandAndCode(@Param("brandId") @Nullable UUID brandId, @Param("code") String code);
}
