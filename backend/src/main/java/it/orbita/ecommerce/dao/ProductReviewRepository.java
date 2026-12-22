package it.orbita.ecommerce.dao;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.ecommerce.entity.ProductReview;
import it.orbita.ecommerce.model.ReviewStatus;

public interface ProductReviewRepository extends JpaRepository<ProductReview, UUID> {

    List<ProductReview> findByOrderId(UUID orderId);

    Page<ProductReview> findByProductIdAndStatusOrderByPublishedAtDesc(
            UUID productId, ReviewStatus status, Pageable pageable);

    List<ProductReview> findByStorefrontIdAndStatusAndShowOnHomeTrueOrderByPublishedAtDesc(
            UUID storefrontId, ReviewStatus status);

    /** Recensioni per il gestionale, dalla piu' recente. */
    @Query("""
            select r from ProductReview r
            where (:status is null or r.status = :status)
            order by r.submittedAt desc
            """)
    Page<ProductReview> search(@Param("status") @Nullable ReviewStatus status, Pageable pageable);

    long countByStatus(ReviewStatus status);

    /** Voto medio e numero delle recensioni pubblicate: righe [prodotto, media, numero]. */
    @Query("""
            select r.productId, avg(r.rating), count(r) from ProductReview r
            where r.productId in :productIds
              and r.status = it.orbita.ecommerce.model.ReviewStatus.PUBLISHED
            group by r.productId
            """)
    List<Object[]> ratings(@Param("productIds") Collection<UUID> productIds);
}
