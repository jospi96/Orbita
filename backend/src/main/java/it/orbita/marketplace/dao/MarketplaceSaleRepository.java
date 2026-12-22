package it.orbita.marketplace.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.marketplace.entity.MarketplaceSale;
import it.orbita.marketplace.model.SaleStatus;

public interface MarketplaceSaleRepository extends JpaRepository<MarketplaceSale, UUID> {

    Optional<MarketplaceSale> findByChannelIdAndOrderIdAndLineId(UUID channelId, String orderId, String lineId);

    Page<MarketplaceSale> findByChannelIdOrderByOrderedAtDesc(UUID channelId, Pageable page);

    long countByChannelIdAndStatus(UUID channelId, SaleStatus status);
}
