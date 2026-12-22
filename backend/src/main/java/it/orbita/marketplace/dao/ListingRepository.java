package it.orbita.marketplace.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.marketplace.entity.Listing;
import it.orbita.marketplace.model.ListingStatus;

public interface ListingRepository extends JpaRepository<Listing, UUID> {

    List<Listing> findByChannelId(UUID channelId);

    Optional<Listing> findByChannelIdAndSku(UUID channelId, String sku);

    Page<Listing> findByChannelIdOrderByTitleAscSkuAsc(UUID channelId, Pageable page);

    Page<Listing> findByChannelIdAndStatusOrderByTitleAscSkuAsc(UUID channelId, ListingStatus status, Pageable page);

    long countByChannelIdAndStatus(UUID channelId, ListingStatus status);
}
