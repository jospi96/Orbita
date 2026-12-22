package it.orbita.marketing.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.model.NewsletterStatus;

public interface MarketingContactRepository extends JpaRepository<MarketingContact, UUID> {

    Optional<MarketingContact> findByToken(String token);

    Optional<MarketingContact> findByStorefrontIdAndEmail(UUID storefrontId, String email);

    long countByNewsletter(NewsletterStatus newsletter);

    /** Contatti per stato e testo (email o nome), dal piu' recente. */
    @Query("""
            select c from MarketingContact c
            where (:newsletter is null or c.newsletter = :newsletter)
              and (:q is null or lower(c.email) like :q or lower(c.firstName) like :q)
            order by c.createdAt desc, c.id
            """)
    Page<MarketingContact> search(
            @Param("newsletter") @Nullable NewsletterStatus newsletter,
            @Param("q") @Nullable String q,
            Pageable pageable);

    @Query("""
            select count(c) from MarketingContact c
            where c.storefrontId = :storefrontId
              and c.newsletter = it.orbita.marketing.model.NewsletterStatus.SUBSCRIBED
              and (:language is null or c.language = :language)
            """)
    long countSubscribers(@Param("storefrontId") UUID storefrontId, @Param("language") @Nullable String language);

    /** Primo blocco di iscritti di una newsletter, in ordine di id. */
    @Query("""
            select c from MarketingContact c
            where c.storefrontId = :storefrontId
              and c.newsletter = it.orbita.marketing.model.NewsletterStatus.SUBSCRIBED
              and (:language is null or c.language = :language)
            order by c.id
            """)
    List<MarketingContact> firstSubscribers(
            @Param("storefrontId") UUID storefrontId, @Param("language") @Nullable String language, Limit limit);

    /** Blocco successivo a {@code after}. */
    @Query("""
            select c from MarketingContact c
            where c.storefrontId = :storefrontId
              and c.newsletter = it.orbita.marketing.model.NewsletterStatus.SUBSCRIBED
              and (:language is null or c.language = :language)
              and c.id > :after
            order by c.id
            """)
    List<MarketingContact> nextSubscribers(
            @Param("storefrontId") UUID storefrontId,
            @Param("language") @Nullable String language,
            @Param("after") UUID after,
            Limit limit);
}
