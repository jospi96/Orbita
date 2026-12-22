package it.orbita.identity.dao;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.identity.entity.AccessProfile;

/** Profili personalizzati, filtrati da Hibernate sul tenant corrente. */
public interface AccessProfileRepository extends JpaRepository<AccessProfile, UUID> {

    List<AccessProfile> findAllByOrderByNameAsc();
}
