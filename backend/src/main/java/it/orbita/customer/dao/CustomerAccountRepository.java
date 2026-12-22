package it.orbita.customer.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.customer.entity.CustomerAccount;

public interface CustomerAccountRepository extends JpaRepository<CustomerAccount, UUID> {

    Optional<CustomerAccount> findByEmail(String email);

    Optional<CustomerAccount> findByGoogleSubject(String googleSubject);
}
