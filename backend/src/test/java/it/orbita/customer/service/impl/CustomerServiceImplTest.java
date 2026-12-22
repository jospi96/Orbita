package it.orbita.customer.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import it.orbita.customer.dao.CustomerRepository;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.entity.Customer;
import it.orbita.customer.mapper.CustomerMapper;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.support.TestEntities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    private static final Instant NOW = Instant.parse("2027-01-11T07:00:00Z");

    @Mock
    CustomerRepository customers;

    private CustomerServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CustomerServiceImpl(
                customers, Mappers.getMapper(CustomerMapper.class), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void existingCustomerIsFoundByNormalizedPhoneAndName() {
        var giulia = TestEntities.withRandomId(new Customer("Giulia", "Rossi", "+393331234567", null, false, NOW));
        when(customers.findByPhoneAndMatchKey("+393331234567", "giulia|rossi")).thenReturn(Optional.of(giulia));

        var response = service.identify(request(" giulia ", "ROSSI", "333 123 4567"));

        assertThat(response.id()).isEqualTo(giulia.getId());
        verify(customers, never()).saveAndFlush(any());
    }

    @Test
    void newCustomerIsCreatedAsGuestWithConsentTimestamp() {
        when(customers.findByPhoneAndMatchKey(any(), any())).thenReturn(Optional.empty());
        when(customers.saveAndFlush(any())).thenAnswer(call -> TestEntities.withRandomId(call.getArgument(0)));

        var response = service.identify(request("Giulia", "Rossi", "333 1234567"));

        assertThat(response.registered()).isFalse();
        assertThat(response.onlineBookingBlocked()).isFalse();
    }

    @Test
    void concurrentCreationReturnsTheCustomerSavedByTheOtherRequest() {
        var saved = TestEntities.withRandomId(new Customer("Giulia", "Rossi", "+393331234567", null, false, NOW));
        when(customers.findByPhoneAndMatchKey("+393331234567", "giulia|rossi"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(saved));
        when(customers.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_customer_identity"));

        var response = service.identify(request("Giulia", "Rossi", "333 1234567"));

        assertThat(response.id()).isEqualTo(saved.getId());
    }

    @Test
    void secondNoShowBlocksOnlineBooking() {
        var giulia = TestEntities.withRandomId(new Customer("Giulia", "Rossi", "3331234567", null, false, NOW));
        when(customers.findById(giulia.getId())).thenReturn(Optional.of(giulia));

        service.recordNoShow(giulia.getId(), 2);
        assertThat(giulia.isOnlineBookingBlocked()).isFalse();
        service.recordNoShow(giulia.getId(), 2);
        assertThat(giulia.isOnlineBookingBlocked()).isTrue();
    }

    @Test
    void missingCustomerIsReportedAsNotFound() {
        var id = UUID.randomUUID();
        when(customers.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getContact(id)).isInstanceOf(ResourceNotFoundException.class);
    }

    private static IdentifyCustomerRequest request(String firstName, String lastName, String phone) {
        return new IdentifyCustomerRequest(firstName, lastName, phone, null, true, false);
    }

    @Test
    void aReturningCustomerCompletesTheCardButCannotReplaceTheEmail() {
        var giulia = TestEntities.withRandomId(new Customer("Giulia", "Rossi", "+393331234567", null, false, NOW));
        when(customers.findByPhoneAndMatchKey("+393331234567", "giulia|rossi")).thenReturn(Optional.of(giulia));
        when(customers.saveAndFlush(giulia)).thenReturn(giulia);

        service.identify(new IdentifyCustomerRequest("Giulia", "Rossi", "3331234567", "g@example.com", true, true));
        service.identify(
                new IdentifyCustomerRequest("Giulia", "Rossi", "3331234567", "altra@example.com", true, false));

        assertThat(giulia.getEmail()).isEqualTo("g@example.com");
        assertThat(giulia.isMarketingConsent()).isTrue();
    }
}
