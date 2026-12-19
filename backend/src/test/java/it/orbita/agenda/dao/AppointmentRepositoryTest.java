package it.orbita.agenda.dao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import it.orbita.agenda.entity.Appointment;
import it.orbita.agenda.entity.AppointmentLine;
import it.orbita.agenda.entity.Operator;
import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.customer.dao.CustomerRepository;
import it.orbita.customer.entity.Customer;
import it.orbita.shared.config.JpaAuditingConfig;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.support.JpaTestConfig;
import it.orbita.tenant.dao.LocationRepository;
import it.orbita.tenant.dao.TenantRepository;
import it.orbita.tenant.entity.Location;
import it.orbita.tenant.entity.Tenant;
import it.orbita.tenant.model.Sector;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Query dell'agenda su H2. Ogni passo gira in una transazione propria, aperta dopo aver impostato
 * il tenant: e' cosi' che Hibernate associa la sessione al tenant corrente.
 */
@DataJpaTest
@ActiveProfiles("test")
@Import(JpaTestConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AppointmentRepositoryTest {

    private static final Instant TEN = Instant.parse("2027-01-12T09:00:00Z");

    @Autowired
    AppointmentRepository appointments;

    @Autowired
    TenantRepository tenants;

    @Autowired
    LocationRepository locations;

    @Autowired
    CustomerRepository customers;

    @Autowired
    OperatorRepository operators;

    @Autowired
    PlatformTransactionManager transactionManager;

    private UUID tenant;
    private UUID location;
    private UUID customer;
    private UUID operator;

    @BeforeEach
    void createTenantData() {
        tenant = inTransaction(() ->
                tenants.save(new Tenant("Salone", Sector.HAIRDRESSER, Set.of())).getId());
        TenantContext.set(tenant);
        location =
                inTransaction(() -> locations.save(new Location("Centro", null)).getId());
        customer = inTransaction(() -> customers
                .save(new Customer("Giulia", "Rossi", "3331234567", null, false, TEN))
                .getId());
        operator = inTransaction(
                () -> operators.save(new Operator("Anna", 1, Set.of(location))).getId());
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void findsOnlyOverlappingAppointmentsWithTheRequestedStatuses() {
        var at10 = inTransaction(() -> appointments.save(appointment(TEN)));
        inTransaction(() -> appointments.save(appointment(TEN.plusSeconds(3600))));
        inTransaction(() -> {
            var cancelled = appointment(TEN.plusSeconds(1800));
            cancelled.cancel();
            return appointments.save(cancelled);
        });

        var found = inTransaction(() -> appointments.findByOperatorIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(
                operator, EnumSet.of(AppointmentStatus.CONFIRMED), TEN.plusSeconds(3600), TEN.plusSeconds(600)));

        assertThat(found).containsExactly(at10);
    }

    @Test
    void savedEntitiesGetTenantAndAuditFields() {
        var saved = inTransaction(() -> appointments.save(appointment(TEN)));

        assertThat(saved.getTenantId()).isEqualTo(tenant);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo(JpaAuditingConfig.SYSTEM_AUDITOR);
        assertThat(saved.getVersion()).isZero();
    }

    @Test
    void otherTenantsDoNotSeeTheAppointment() {
        var saved = inTransaction(() -> appointments.save(appointment(TEN)));

        TenantContext.set(UUID.randomUUID());

        assertThat(inTransaction(() -> appointments.findById(saved.getId()))).isEmpty();
    }

    private <T> T inTransaction(Supplier<T> action) {
        return new TransactionTemplate(transactionManager).execute(status -> action.get());
    }

    private Appointment appointment(Instant start) {
        return new Appointment(
                customer,
                location,
                operator,
                start,
                List.of(new AppointmentLine(UUID.randomUUID(), "Taglio", 45, new BigDecimal("30.00"))),
                BookingChannel.STAFF,
                null,
                false);
    }
}
