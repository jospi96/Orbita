package it.orbita.customer.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.customer.entity.Customer;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /** Cerca per identità: telefono normalizzato e {@link Customer#matchKey(String, String)}. */
    Optional<Customer> findByPhoneAndMatchKey(String phone, String matchKey);

    List<Customer> findByEmailIgnoreCase(String email);
}
