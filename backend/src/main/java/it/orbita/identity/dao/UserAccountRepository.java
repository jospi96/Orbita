package it.orbita.identity.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import it.orbita.identity.entity.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsBySuperAdminTrue();

    /** Ricerca per nome o email; {@code pattern} e' gia' minuscolo e con i caratteri jolly. */
    @Query("""
            select u from UserAccount u
            where lower(u.displayName) like :pattern escape '!' or u.email like :pattern escape '!'
            order by lower(u.displayName), u.id
            """)
    Page<UserAccount> search(@Param("pattern") String pattern, Pageable pageable);

    List<UserAccount> findByIdInOrderByDisplayNameAsc(Collection<UUID> ids);
}
