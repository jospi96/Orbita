package it.orbita.ecommerce.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.ecommerce.entity.ShopAccount;

public interface ShopAccountRepository extends JpaRepository<ShopAccount, UUID> {

    Optional<ShopAccount> findByEmail(String email);

    Optional<ShopAccount> findByGoogleSubject(String googleSubject);
}
