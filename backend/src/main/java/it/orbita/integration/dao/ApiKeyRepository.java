package it.orbita.integration.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.integration.entity.ApiKey;

public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {

    List<ApiKey> findAllByOrderByActiveDescCreatedAtDesc();

    /** Senza filtro sul tenant: e' la chiave a dire di quale azienda si tratta. */
    Optional<ApiKey> findByKeyHash(String keyHash);

    @Modifying
    @Query("update ApiKey k set k.lastUsedAt = :now where k.id = :id")
    void used(@Param("id") UUID id, @Param("now") Instant now);
}
