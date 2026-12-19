package it.orbita.identity.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.identity.entity.Membership;

/**
 * Appartenenze ai tenant. Con un tenant nel contesto Hibernate filtra sul tenant corrente; al login
 * il contesto e' vuoto (tenant radice) e si vedono le appartenenze dell'utente in tutti i tenant.
 */
public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    List<Membership> findByUserId(UUID userId);

    Optional<Membership> findByUserIdAndTenantId(UUID userId, UUID tenantId);
}
