package it.orbita.inventory.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.inventory.entity.StockPolicy;

public interface StockPolicyRepository extends JpaRepository<StockPolicy, UUID> {

    Optional<StockPolicy> findByProductId(UUID productId);

    List<StockPolicy> findByProductIdIn(Collection<UUID> productIds);
}
