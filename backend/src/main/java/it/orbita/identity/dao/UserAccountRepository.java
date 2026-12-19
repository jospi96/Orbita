package it.orbita.identity.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.identity.entity.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsBySuperAdminTrue();

    List<UserAccount> findByIdInOrderByDisplayNameAsc(Collection<UUID> ids);
}
