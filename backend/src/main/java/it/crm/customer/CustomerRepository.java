package it.crm.customer;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByPhoneAndFirstNameIgnoreCaseAndLastNameIgnoreCase(String phone, String firstName,
            String lastName);
}
