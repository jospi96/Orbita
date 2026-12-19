package it.orbita.customer.dao;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import it.orbita.customer.entity.Customer;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByPhoneAndFirstNameIgnoreCaseAndLastNameIgnoreCase(
            String phone, String firstName, String lastName);
}
