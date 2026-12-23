package it.orbita.demo;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import it.orbita.billing.dto.BillingSettingsDto;
import it.orbita.billing.dto.SellerDto;
import it.orbita.billing.service.BillingSettingsService;
import it.orbita.consulting.dto.ActivityDto;
import it.orbita.consulting.dto.ClientContactDto;
import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.OfferLineRequest;
import it.orbita.consulting.dto.OfferOutcomeRequest;
import it.orbita.consulting.dto.OfferRequest;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.service.ClientCompanyService;
import it.orbita.consulting.service.ConsultingSettingsService;
import it.orbita.consulting.service.OfferService;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.UserService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;
import it.orbita.workforce.dto.AgreementRequest;
import it.orbita.workforce.dto.AgreementResponse;
import it.orbita.workforce.dto.AgreementTemplate;
import it.orbita.workforce.dto.ContractRequest;
import it.orbita.workforce.dto.EmployeeRequest;
import it.orbita.workforce.model.EmployeeKind;
import it.orbita.workforce.service.AgreementService;
import it.orbita.workforce.service.EmployeeService;
import it.orbita.workforce.service.PayService;

/** Con il profilo "demo" crea una societa' di consulenza con persone, stipendi, offerte e una commessa inventati. */
@Component
@Profile("demo")
@Order(10)
class DemoConsultingLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoConsultingLoader.class);
    static final String DEMO_COMPANY = "Consulenza Demo";

    private final TenantService tenants;
    private final UserService users;
    private final AgreementService agreements;
    private final EmployeeService employees;
    private final PayService pay;
    private final ClientCompanyService clients;
    private final OfferService offers;
    private final ConsultingSettingsService settings;
    private final BillingSettingsService billing;
    private final Clock clock;

    DemoConsultingLoader(
            TenantService tenants,
            UserService users,
            AgreementService agreements,
            EmployeeService employees,
            PayService pay,
            ClientCompanyService clients,
            OfferService offers,
            ConsultingSettingsService settings,
            BillingSettingsService billing,
            Clock clock) {
        this.tenants = tenants;
        this.users = users;
        this.agreements = agreements;
        this.employees = employees;
        this.pay = pay;
        this.clients = clients;
        this.offers = offers;
        this.settings = settings;
        this.billing = billing;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (tenants.findAll().stream().anyMatch(tenant -> tenant.name().equals(DEMO_COMPANY))) {
            return;
        }
        UUID company = tenants.create(new CreateTenantRequest(DEMO_COMPANY, Sector.CONSULTING, Set.of()))
                .id();
        TenantContext.runAs(company, this::populate);
        log.info("Azienda demo di consulenza creata: {}. Account: admin@consulenza-demo.it / Demo-admin-2026", company);
    }

    private void populate() {
        users.addMember(new CreateUserRequest(
                "admin@consulenza-demo.it", "Admin consulenza", "Demo-admin-2026", Set.of(SystemRole.ADMIN)));
        UUID leadUser = account("elena", "Elena Marchetti", SystemRole.PROJECT_LEAD);
        UUID javaUser = account("davide", "Davide Ferri", SystemRole.CONSULTANT);
        account("paola", "Paola Riva", SystemRole.ACCOUNTANT);
        AgreementResponse metal = agreement("METALMECCANICA_INDUSTRIA");
        AgreementResponse retail = agreement("COMMERCIO_CONFCOMMERCIO");
        UUID lead = person(
                EmployeeKind.EMPLOYEE, "Elena", "Marchetti", "Responsabile di commessa", "Analisi", null, leadUser);
        UUID java =
                person(EmployeeKind.EMPLOYEE, "Davide", "Ferri", "Sviluppatore senior", "Java, Spring", lead, javaUser);
        UUID web = person(EmployeeKind.EMPLOYEE, "Sofia", "Galli", "Sviluppatrice", "Angular, TypeScript", lead, null);
        UUID external = person(EmployeeKind.EXTERNAL, "Luca", "Moretti", "Sistemista", "Linux, reti", lead, null);
        salary(lead, metal, "B3", new Pay("2838.99", "81.92", "650"), since(5, 9));
        salary(java, metal, "C3", new Pay("2211.43", "0", "300"), since(1, 3));
        salary(web, retail, "III", new Pay("2024.38", "21.95", "0"), since(4, 6));
        pay.addContract(
                external,
                new ContractRequest(start(), null, null, null, null, null, null, null, new BigDecimal("280"), null));
        UUID client = clients.create(new ClientRequest(
                        "Officine Aurora",
                        "12345678903",
                        null,
                        null,
                        null,
                        "Via dell'Industria 12",
                        "20100",
                        "Milano",
                        "MI",
                        "IT",
                        30,
                        true,
                        null,
                        null,
                        true,
                        List.of(new ClientContactDto("Bruna Neri", "Acquisti", "bruna.neri@example.com", null))))
                .id();
        billing.update(new BillingSettingsDto(
                new SellerDto(
                        "Consulenza Demo S.r.l.",
                        "01234567897",
                        null,
                        "RF01",
                        "Via Torino 5",
                        "20123",
                        "Milano",
                        "MI",
                        null,
                        null),
                false,
                false,
                true,
                "N2.2",
                null,
                "IT60X0542811101000000123456"));
        UUID accepted = offer(
                client,
                lead,
                "Portale per i rivenditori",
                line(java, "Sviluppo Java", WorkUnit.DAY, "420", "40"),
                line(web, "Sviluppo Angular", WorkUnit.DAY, "360", "35"));
        settings.updateActivities(
                List.of(new ActivityDto(null, "Formazione", true), new ActivityDto(null, "Riunioni interne", true)));
        offers.recordOutcome(accepted, new OfferOutcomeRequest(true, null));
        offer(
                client,
                lead,
                "Assistenza ai server",
                line(external, "Assistenza sistemistica", WorkUnit.MONTH, "1500", "12"),
                line(null, "Migrazione iniziale", WorkUnit.FIXED, "3200", "1"));
    }

    private UUID offer(UUID client, UUID manager, String title, OfferLineRequest... lines) {
        LocalDate today = LocalDate.now(clock);
        return offers.create(new OfferRequest(
                        client,
                        manager,
                        "Bruna Neri",
                        "bruna.neri@example.com",
                        title,
                        today.withDayOfMonth(1),
                        today.plusMonths(6),
                        today.plusDays(30),
                        null,
                        null,
                        null,
                        List.of(lines)))
                .id();
    }

    private UUID account(String user, String name, SystemRole role) {
        return users.addMember(
                        new CreateUserRequest(user + "@consulenza-demo.it", name, "Demo-staff-2026", Set.of(role)))
                .userId();
    }

    private static OfferLineRequest line(
            @Nullable UUID person, String work, WorkUnit unit, String rate, String quantity) {
        return new OfferLineRequest(person, work, unit, new BigDecimal(rate), new BigDecimal(quantity));
    }

    private AgreementResponse agreement(String code) {
        AgreementRequest template = agreements.templates().stream()
                .filter(candidate -> candidate.code().equals(code))
                .map(AgreementTemplate::agreement)
                .findFirst()
                .orElseThrow();
        return agreements.create(template);
    }

    private UUID person(
            EmployeeKind kind,
            String firstName,
            String lastName,
            String job,
            String skills,
            @Nullable UUID manager,
            @Nullable UUID user) {
        return employees
                .create(new EmployeeRequest(
                        kind, firstName, lastName, null, null, null, null, job, skills, manager, user, null, true))
                .id();
    }

    /** Paga base, scatti gia' maturati e superminimo. */
    private record Pay(String base, String seniority, String superminimum) {}

    private void salary(UUID person, AgreementResponse agreement, String level, Pay amounts, LocalDate seniorityFrom) {
        pay.addContract(
                person,
                new ContractRequest(
                        start(),
                        null,
                        agreement.id(),
                        level,
                        new BigDecimal(100),
                        new BigDecimal(amounts.base()),
                        new BigDecimal(amounts.seniority()),
                        new BigDecimal(amounts.superminimum()),
                        null,
                        seniorityFrom));
    }

    /** Primo giorno di un mese di qualche anno fa. */
    private LocalDate since(int years, int month) {
        return start().minusYears(years).withMonth(month);
    }

    private LocalDate start() {
        return LocalDate.now(clock).withDayOfYear(1);
    }
}
