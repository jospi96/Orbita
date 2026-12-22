package it.orbita.demo;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.agenda.dto.BookAppointmentRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.agenda.service.CatalogService;
import it.orbita.agenda.service.StaffService;
import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.customer.service.CustomerService;
import it.orbita.helpdesk.dto.OpenSupportRequest;
import it.orbita.helpdesk.model.SupportTopic;
import it.orbita.helpdesk.service.CustomerSupportService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;

/**
 * Con il profilo "demo" crea il cliente di prova nel salone e nel negozio: ha un appuntamento, gli
 * ordini gia' fatti con la stessa email e una richiesta di assistenza. Una volta sola.
 */
@Component
@Profile("demo")
@Order(9)
class DemoCustomerLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoCustomerLoader.class);
    /** Una dei clienti di DemoSalesLoader. */
    private static final String EMAIL = "giulia@clienti-demo.example";

    private static final String PASSWORD = "Demo-cliente-2026";
    private static final String PHONE = "3339998877";

    private final TenantService tenants;
    private final CustomerAccountService accounts;
    private final CustomerService customers;
    private final CustomerSupportService support;
    private final CatalogService catalog;
    private final StaffService staff;
    private final BookingService booking;
    private final Clock clock;

    DemoCustomerLoader(
            TenantService tenants,
            CustomerAccountService accounts,
            CustomerService customers,
            CustomerSupportService support,
            CatalogService catalog,
            StaffService staff,
            BookingService booking,
            Clock clock) {
        this.tenants = tenants;
        this.accounts = accounts;
        this.customers = customers;
        this.support = support;
        this.catalog = catalog;
        this.staff = staff;
        this.booking = booking;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        tenants.findAll().forEach(tenant -> {
            if (tenant.name().equals(DemoDataLoader.DEMO_TENANT)) {
                TenantContext.runAs(tenant.id(), () -> create(true));
            } else if (tenant.name().equals(DemoShopDataLoader.DEMO_SHOP)) {
                TenantContext.runAs(tenant.id(), () -> create(false));
            }
        });
    }

    private void create(boolean salon) {
        CustomerSession session;
        try {
            session = accounts.register(new CustomerRegisterRequest(EMAIL, "Giulia", "Conti", PHONE, PASSWORD), "demo");
        } catch (BusinessRuleException e) {
            return; // c'e' gia'
        }
        accounts.verifyEmail(accounts.verificationLink(session.account().id()).secret());
        if (salon) {
            book(session);
        }
        support.open(
                session.token(),
                new OpenSupportRequest(
                        SupportTopic.OTHER,
                        null,
                        salon ? "Prodotti per capelli colorati" : "Buono regalo",
                        salon
                                ? "Che shampoo mi consigliate dopo il colore? Vorrei prenderlo al prossimo appuntamento."
                                : "Si puo' comprare un buono regalo? Mi servirebbe entro la settimana prossima.",
                        "it"));
        accounts.logout(session.token());
        log.info("Cliente demo: {} / {}", EMAIL, PASSWORD);
    }

    private void book(CustomerSession session) {
        ServiceResponse service = catalog.listServices().stream()
                .filter(s -> s.name().equals("Piega"))
                .findFirst()
                .orElseThrow();
        OperatorResponse operator = staff.listOperators().stream()
                .filter(o -> o.displayName().equals("Elisa"))
                .findFirst()
                .orElseThrow();
        ZonedDateTime day = ZonedDateTime.now(clock.withZone(ZoneId.of("Europe/Rome")))
                .plusDays(5)
                .with(LocalTime.of(15, 0));
        while (day.getDayOfWeek() == DayOfWeek.SUNDAY || day.getDayOfWeek() == DayOfWeek.MONDAY) {
            day = day.plusDays(1);
        }
        booking.book(
                new BookAppointmentRequest(
                        customers
                                .identify(new IdentifyCustomerRequest("Giulia", "Conti", PHONE, EMAIL, true, false))
                                .id(),
                        operator.locationIds().iterator().next(),
                        operator.id(),
                        day.toInstant(),
                        List.of(service.id()),
                        BookingChannel.WEB,
                        false),
                session.account().id());
    }
}
