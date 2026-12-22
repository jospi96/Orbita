package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.billing.dto.DocumentSummaryResponse;
import it.orbita.billing.dto.IssuedDocument;
import it.orbita.billing.dto.ServiceInvoiceRequest;
import it.orbita.billing.service.ServiceInvoiceService;
import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dao.ClientInvoiceRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.dto.ClientContactDto;
import it.orbita.consulting.dto.ClientInvoiceRequest;
import it.orbita.consulting.dto.ClientInvoiceResponse;
import it.orbita.consulting.dto.ConfirmationRequest;
import it.orbita.consulting.dto.InvoiceProposal;
import it.orbita.consulting.dto.InvoiceProposalLine;
import it.orbita.consulting.dto.InvoicingResponse;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.ClientInvoice;
import it.orbita.consulting.entity.ConsultingSettings;
import it.orbita.consulting.entity.InvoicedExpense;
import it.orbita.consulting.entity.InvoicedWork;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.entity.ServiceVat;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.BillingHold;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.service.InvoicingService;
import it.orbita.consulting.util.OfferPdf;
import it.orbita.consulting.util.PaymentTerms;
import it.orbita.consulting.util.ServiceVats;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class InvoicingServiceImpl implements InvoicingService {

    private static final String ACTIVITY = "CONSULTING_INVOICE_CHANGED";
    private final BillableWorkServiceImpl billable;
    private final ProjectExpenseServiceImpl expenses;
    private final HoursConfirmationServiceImpl confirmations;
    private final ClientInvoiceRepository invoices;
    private final ProjectRepository projects;
    private final ClientCompanyRepository clients;
    private final TimesheetRepository timesheets;
    private final ConsultantServiceImpl consultants;
    private final ConsultingSettingsServiceImpl settings;
    private final ServiceInvoiceService billing;
    private final ActivityLog activities;

    InvoicingServiceImpl(
            BillableWorkServiceImpl billable,
            ProjectExpenseServiceImpl expenses,
            HoursConfirmationServiceImpl confirmations,
            ClientInvoiceRepository invoices,
            ProjectRepository projects,
            ClientCompanyRepository clients,
            TimesheetRepository timesheets,
            ConsultantServiceImpl consultants,
            ConsultingSettingsServiceImpl settings,
            ServiceInvoiceService billing,
            ActivityLog activities) {
        this.billable = billable;
        this.expenses = expenses;
        this.confirmations = confirmations;
        this.invoices = invoices;
        this.projects = projects;
        this.clients = clients;
        this.timesheets = timesheets;
        this.consultants = consultants;
        this.settings = settings;
        this.billing = billing;
        this.activities = activities;
    }

    /** Commessa e mese: l'unita' che il cliente conferma. */
    private record ProjectMonth(UUID projectId, LocalDate month) {}

    @Override
    public InvoicingResponse proposals(LocalDate month) {
        LocalDate until = month.withDayOfMonth(1);
        ConsultingSettings current = settings.current();
        List<Project> all = projects.findAllWithLines();
        Map<UUID, List<BillableWorkServiceImpl.Work>> works =
                billable.upTo(until, all, current.getHoursPerDay()).stream()
                        .collect(Collectors.groupingBy(work -> work.project().getClientId()));
        Map<UUID, List<ProjectExpenseServiceImpl.Rebill>> rebills = expenses.toRebill(until, all).stream()
                .collect(Collectors.groupingBy(rebill -> rebill.project().getClientId()));
        Map<UUID, BigDecimal> waiting = waitingByClient(all, billable.waitingHours(until));
        Map<UUID, String> people = consultants.names();
        List<InvoiceProposal> proposals = clients.findAllWithContacts().stream()
                .filter(client -> works.containsKey(client.getId())
                        || rebills.containsKey(client.getId())
                        || waiting.containsKey(client.getId()))
                .map(client -> proposal(
                        client,
                        works.getOrDefault(client.getId(), List.of()),
                        rebills.getOrDefault(client.getId(), List.of()),
                        waiting.getOrDefault(client.getId(), BigDecimal.ZERO),
                        current,
                        people))
                .toList();
        return new InvoicingResponse(billing.configured(), proposals);
    }

    private static Map<UUID, BigDecimal> waitingByClient(List<Project> all, Map<UUID, BigDecimal> byLine) {
        Map<UUID, BigDecimal> result = new HashMap<>();
        for (Project project : all) {
            for (ProjectLine line : project.getLines()) {
                BigDecimal hours = byLine.get(line.getId());
                if (hours != null) {
                    result.merge(project.getClientId(), hours, BigDecimal::add);
                }
            }
        }
        return result;
    }

    private InvoiceProposal proposal(
            ClientCompany client,
            List<BillableWorkServiceImpl.Work> works,
            List<ProjectExpenseServiceImpl.Rebill> rebills,
            BigDecimal waitingHours,
            ConsultingSettings current,
            Map<UUID, String> people) {
        Map<ProjectMonth, HoursConfirmationServiceImpl.State> states = confirmationStates(works);
        return new InvoiceProposal(
                client.getId(),
                client.getName(),
                missing(client),
                ServiceVats.toDto(vat(client, current)),
                OfferPdf.payment(client.getPaymentDays(), client.isEndOfMonth()),
                PaymentTerms.dueOn(billing.today(), client.getPaymentDays(), client.isEndOfMonth()),
                waitingHours,
                Stream.concat(
                                works.stream().map(work -> toLine(work, hold(work, states), people)),
                                rebills.stream().map(rebill -> toLine(rebill, people)))
                        .toList(),
                states.values().stream()
                        .map(HoursConfirmationServiceImpl.State::response)
                        .toList(),
                client.getContacts().stream()
                        .filter(contact -> contact.getEmail() != null)
                        .map(c -> new ClientContactDto(c.getName(), c.getJobTitle(), c.getEmail(), c.getPhone()))
                        .toList());
    }

    /** Conferme delle commesse che le chiedono, per i mesi con ore da fatturare. */
    private Map<ProjectMonth, HoursConfirmationServiceImpl.State> confirmationStates(
            List<BillableWorkServiceImpl.Work> works) {
        Map<ProjectMonth, HoursConfirmationServiceImpl.State> states = new LinkedHashMap<>();
        for (BillableWorkServiceImpl.Work work : works) {
            if (work.hours() != null && work.month() != null && work.project().isConfirmHours()) {
                states.computeIfAbsent(
                        new ProjectMonth(work.project().getId(), work.month()),
                        key -> confirmations.state(work.project(), key.month()));
            }
        }
        return states;
    }

    private static @Nullable BillingHold hold(
            BillableWorkServiceImpl.Work work, Map<ProjectMonth, HoursConfirmationServiceImpl.State> states) {
        if (work.hours() == null || work.month() == null) {
            return null;
        }
        HoursConfirmationServiceImpl.State state =
                states.get(new ProjectMonth(work.project().getId(), work.month()));
        return state == null ? null : state.hold();
    }

    private static InvoiceProposalLine toLine(
            BillableWorkServiceImpl.Work work, @Nullable BillingHold hold, Map<UUID, String> people) {
        ProjectLine line = work.line();
        return new InvoiceProposalLine(
                work.key(),
                work.project().getId(),
                HoursConfirmationServiceImpl.name(work.project()),
                work.project().getPurchaseOrder(),
                line.getDescription(),
                people.get(line.getEmployeeId()),
                work.month(),
                line.getUnit(),
                work.quantity(),
                line.getRate(),
                work.amount().setScale(2, RoundingMode.HALF_UP),
                work.hours(),
                work.due(),
                hold);
    }

    private static InvoiceProposalLine toLine(ProjectExpenseServiceImpl.Rebill rebill, Map<UUID, String> people) {
        BigDecimal amount = rebill.expense().rebillable();
        return new InvoiceProposalLine(
                rebill.key(),
                rebill.project().getId(),
                HoursConfirmationServiceImpl.name(rebill.project()),
                rebill.project().getPurchaseOrder(),
                rebill.description(),
                people.get(rebill.expense().employeeId()),
                rebill.month(),
                WorkUnit.FIXED,
                BigDecimal.ONE,
                amount,
                amount,
                null,
                true,
                null);
    }

    @Override
    @Transactional
    public ClientInvoiceResponse issue(ClientInvoiceRequest request) {
        // Prima il cliente e poi le ore: due emissioni insieme si mettono in fila e nessuno riapre le ore.
        ClientCompany client = clients.lockById(request.clientId())
                .orElseThrow(() -> new ResourceNotFoundException("Azienda cliente", request.clientId()));
        LocalDate until = request.month().withDayOfMonth(1);
        List<Project> own = projects.findAllWithLines().stream()
                .filter(project -> project.getClientId().equals(client.getId()))
                .toList();
        lockHours(own, until);
        ConsultingSettings current = settings.current();
        List<BillableWorkServiceImpl.Work> chosen = chosen(request, own, until, current);
        List<ProjectExpenseServiceImpl.Rebill> rebills = chosenExpenses(request, own, until);
        List<String> missing = missing(client);
        if (!missing.isEmpty()) {
            throw invalid("Completa i dati di " + client.getName() + ": " + String.join(", ", missing));
        }
        LocalDate dueOn = PaymentTerms.dueOn(billing.today(), client.getPaymentDays(), client.isEndOfMonth());
        Map<UUID, String> people = consultants.names();
        ServiceVat vat = vat(client, current);
        IssuedDocument document = billing.issue(new ServiceInvoiceRequest(
                party(client),
                request.subject().trim(),
                dueOn,
                new ServiceInvoiceRequest.Vat(vat.getRate(), vat.getNature(), vat.getNote()),
                Stream.concat(
                                chosen.stream().map(work -> invoiceLine(work, people)),
                                rebills.stream().map(rebill -> invoiceLine(rebill, people)))
                        .toList()));
        ClientInvoice invoice = invoices.save(new ClientInvoice(
                client.getId(),
                until,
                dueOn,
                toDocument(document),
                chosen.stream()
                        .map(work -> new InvoicedWork(
                                work.project().getId(),
                                work.line().getId(),
                                work.month(),
                                work.quantity(),
                                work.line().getRate()))
                        .toList(),
                rebills.stream()
                        .map(rebill -> new InvoicedExpense(
                                rebill.expense().reportId(),
                                rebill.project().getId(),
                                rebill.expense().rebillable()))
                        .toList()));
        activities.record(ACTIVITY, "Fattura " + invoice.getNumber() + " emessa a " + client.getName());
        return toResponse(invoice, client.getName(), statusOf(List.of(invoice)));
    }

    private void lockHours(List<Project> own, LocalDate until) {
        Set<UUID> people = own.stream()
                .flatMap(project -> project.getLines().stream())
                .map(ProjectLine::getEmployeeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        timesheets.lockUntil(people, until);
    }

    private List<BillableWorkServiceImpl.Work> chosen(
            ClientInvoiceRequest request, List<Project> own, LocalDate until, ConsultingSettings current) {
        Set<String> keys = request.lines().stream()
                .filter(key -> !ProjectExpenseServiceImpl.isKey(key))
                .collect(Collectors.toSet());
        List<BillableWorkServiceImpl.Work> chosen = billable.upTo(until, own, current.getHoursPerDay()).stream()
                .filter(work -> keys.contains(work.key()))
                .toList();
        requireSame(keys, chosen);
        Map<ProjectMonth, HoursConfirmationServiceImpl.State> states = confirmationStates(chosen);
        if (chosen.stream().anyMatch(work -> hold(work, states) != null)) {
            throw invalid("Ci sono ore che il cliente non ha ancora confermato");
        }
        return chosen;
    }

    private List<ProjectExpenseServiceImpl.Rebill> chosenExpenses(
            ClientInvoiceRequest request, List<Project> own, LocalDate until) {
        Set<String> keys = request.lines().stream()
                .filter(ProjectExpenseServiceImpl::isKey)
                .collect(Collectors.toSet());
        if (keys.isEmpty()) {
            return List.of();
        }
        List<ProjectExpenseServiceImpl.Rebill> chosen = expenses.toRebill(until, own).stream()
                .filter(rebill -> keys.contains(rebill.key()))
                .toList();
        requireSame(keys, chosen);
        return chosen;
    }

    private static void requireSame(Set<String> keys, List<?> found) {
        if (found.size() != keys.size()) {
            throw new InvalidStateException(
                    ConsultingErrorCode.PROPOSAL_CHANGED,
                    "La proposta e' cambiata: ricarica la pagina e ricontrolla le righe");
        }
    }

    private static ServiceInvoiceRequest.Party party(ClientCompany c) {
        return new ServiceInvoiceRequest.Party(
                c.getName(),
                c.getTaxCode(),
                c.getVatId(),
                c.getSdiCode(),
                c.getPec(),
                Objects.requireNonNull(c.getLine()),
                Objects.requireNonNull(c.getPostalCode()),
                Objects.requireNonNull(c.getCity()),
                c.getProvince(),
                c.getCountry());
    }

    private static ServiceInvoiceRequest.Line invoiceLine(BillableWorkServiceImpl.Work work, Map<UUID, String> people) {
        List<String> parts = new ArrayList<>();
        parts.add(HoursConfirmationServiceImpl.name(work.project()) + ": "
                + work.line().getDescription());
        String person = people.get(work.line().getEmployeeId());
        if (person != null) {
            parts.add(person);
        }
        if (work.month() != null) {
            parts.add(HoursConfirmationServiceImpl.MONTH.format(work.month()));
        }
        return new ServiceInvoiceRequest.Line(
                String.join(", ", parts),
                work.quantity(),
                unit(work.line().getUnit(), work.quantity()),
                work.line().getRate(),
                work.project().getPurchaseOrder());
    }

    private static ServiceInvoiceRequest.Line invoiceLine(
            ProjectExpenseServiceImpl.Rebill rebill, Map<UUID, String> people) {
        String description = String.join(
                ", ",
                HoursConfirmationServiceImpl.name(rebill.project()),
                rebill.description(),
                people.get(rebill.expense().employeeId()));
        return new ServiceInvoiceRequest.Line(
                description,
                BigDecimal.ONE,
                unit(WorkUnit.FIXED, BigDecimal.ONE),
                rebill.expense().rebillable(),
                rebill.project().getPurchaseOrder());
    }

    private static String unit(WorkUnit unit, BigDecimal quantity) {
        boolean one = quantity.compareTo(BigDecimal.ONE) == 0;
        return switch (unit) {
            case HOUR -> one ? "ora" : "ore";
            case DAY -> one ? "giornata" : "giornate";
            case MONTH -> one ? "mese" : "mesi";
            case FIXED -> "a corpo";
        };
    }

    @Override
    public List<ClientInvoiceResponse> invoices() {
        List<ClientInvoice> all = invoices.findAllByOrderByIssuedOnDescCreatedAtDesc();
        Map<UUID, String> names =
                clients.findAll().stream().collect(Collectors.toMap(ClientCompany::getId, ClientCompany::getName));
        Map<UUID, DocumentSummaryResponse> documents = statusOf(all);
        return all.stream()
                .map(invoice -> toResponse(invoice, names.get(invoice.getClientId()), documents))
                .toList();
    }

    @Override
    @Transactional
    public ClientInvoiceResponse credit(UUID id, String reason) {
        ClientInvoice invoice = invoices.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Fattura", id));
        invoice.requireNotCredited();
        IssuedDocument note = billing.reverse(invoice.getDocumentId(), reason.trim());
        invoice.credit(toDocument(note));
        activities.record(
                ACTIVITY, "Fattura " + invoice.getNumber() + " stornata con la nota di credito " + note.number());
        String client = clients.findById(invoice.getClientId()).orElseThrow().getName();
        return toResponse(invoice, client, statusOf(List.of(invoice)));
    }

    @Override
    @Transactional
    public void askConfirmation(ConfirmationRequest request) {
        Project project = projects.findById(request.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Commessa", request.projectId()));
        if (!project.isConfirmHours()) {
            throw invalid("Questa commessa non chiede la conferma delle ore al cliente");
        }
        ClientCompany client = clients.findById(project.getClientId()).orElseThrow();
        confirmations.ask(project, client, request);
        activities.record(
                ACTIVITY,
                "Ore della commessa " + project.getNumber() + " di "
                        + HoursConfirmationServiceImpl.MONTH.format(request.month()) + " mandate a "
                        + request.contactEmail() + " per la conferma");
    }

    private Map<UUID, DocumentSummaryResponse> statusOf(List<ClientInvoice> list) {
        return billing.find(list.stream().map(ClientInvoice::getDocumentId).toList()).stream()
                .collect(Collectors.toMap(DocumentSummaryResponse::id, Function.identity()));
    }

    private static ServiceVat vat(ClientCompany client, ConsultingSettings current) {
        return client.getVat() == null ? current.getVat() : client.getVat();
    }

    /** Cosa manca al cliente per una fattura elettronica. */
    private static List<String> missing(ClientCompany client) {
        List<String> missing = new ArrayList<>();
        if (client.getVatId() == null && client.getTaxCode() == null) {
            missing.add("partita IVA");
        }
        if (client.getLine() == null) {
            missing.add("indirizzo");
        }
        if (client.getPostalCode() == null) {
            missing.add("CAP");
        }
        if (client.getCity() == null) {
            missing.add("città");
        }
        return missing;
    }

    private static ClientInvoice.Document toDocument(IssuedDocument document) {
        return new ClientInvoice.Document(
                document.id(), document.number(), document.issueDate(), document.taxable(), document.total());
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(ConsultingErrorCode.INVALID_INVOICE, message);
    }

    private static ClientInvoiceResponse toResponse(
            ClientInvoice i, String clientName, Map<UUID, DocumentSummaryResponse> documents) {
        DocumentSummaryResponse document = documents.get(i.getDocumentId());
        return new ClientInvoiceResponse(
                i.getId(),
                i.getDocumentId(),
                i.getNumber(),
                clientName,
                i.getMonth(),
                i.getIssuedOn(),
                i.getDueOn(),
                i.getTaxable(),
                i.getTotal(),
                document == null ? null : document.sdiStatus(),
                document == null ? null : document.sdiMessage(),
                i.getCreditedOn(),
                i.getCreditId(),
                i.getCreditNumber());
    }
}
