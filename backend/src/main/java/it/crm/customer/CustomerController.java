package it.crm.customer;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Identificazione del cliente finale in prenotazione (ospite). TODO: registrazione con OTP. */
@RestController
@RequestMapping("/api/customers")
class CustomerController {

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    record IdentifyRequest(@NotBlank String firstName, @NotBlank String lastName, @NotBlank String phone,
            @Email String email, @AssertTrue(message = "Il consenso privacy e' obbligatorio") boolean privacyConsent,
            boolean marketingConsent) {
    }

    record CustomerDto(UUID id, String firstName, String lastName, boolean onlineBookingBlocked) {
    }

    @PostMapping("/identify")
    CustomerDto identify(@Valid @RequestBody IdentifyRequest r) {
        Customer c = customers.findOrCreate(r.firstName(), r.lastName(), r.phone(), r.email(), r.marketingConsent());
        return new CustomerDto(c.getId(), c.getFirstName(), c.getLastName(), c.isOnlineBookingBlocked());
    }
}
