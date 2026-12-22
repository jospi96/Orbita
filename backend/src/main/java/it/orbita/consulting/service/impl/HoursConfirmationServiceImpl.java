package it.orbita.consulting.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import it.orbita.consulting.dao.HoursConfirmationRepository;
import it.orbita.consulting.dao.TimesheetRepository;
import it.orbita.consulting.dto.ConfirmationRequest;
import it.orbita.consulting.dto.HoursConfirmationResponse;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.ConfirmedHours;
import it.orbita.consulting.entity.HoursConfirmation;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.entity.ProjectLine;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.model.BillingHold;
import it.orbita.consulting.model.ConfirmationStatus;
import it.orbita.consulting.model.TimesheetStatus;
import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.util.HoursPdf;
import it.orbita.identity.service.UserService;
import it.orbita.notification.dto.FileMail;
import it.orbita.notification.service.FileMailService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.RandomCodes;

/** Richieste al cliente di confermare le ore, con email e PDF. Lavora nella transazione di chi chiama. */
@Service
class HoursConfirmationServiceImpl {

    static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);

    private final HoursConfirmationRepository confirmations;
    private final TimesheetRepository timesheets;
    private final ConsultantServiceImpl consultants;
    private final ConsultingSettingsServiceImpl settings;
    private final OfferMailServiceImpl offerMails;
    private final UserService users;
    private final FileMailService mails;
    private final Clock clock;
    private final String baseUrl;

    HoursConfirmationServiceImpl(
            HoursConfirmationRepository confirmations,
            TimesheetRepository timesheets,
            ConsultantServiceImpl consultants,
            ConsultingSettingsServiceImpl settings,
            OfferMailServiceImpl offerMails,
            UserService users,
            FileMailService mails,
            Clock clock,
            @Value("${orbita.shop.base-url:}") String baseUrl) {
        this.confirmations = confirmations;
        this.timesheets = timesheets;
        this.consultants = consultants;
        this.settings = settings;
        this.offerMails = offerMails;
        this.users = users;
        this.mails = mails;
        this.clock = clock;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    /** Stato della conferma, con il motivo per cui le ore non si possono ancora fatturare. */
    record State(
            HoursConfirmationResponse response, @Nullable BillingHold hold) {}

    State state(Project project, LocalDate month) {
        List<ConfirmedHours> hours = approved(project, month);
        // Se le ore sono cambiate la risposta di prima non vale: e' come non averla mai chiesta.
        HoursConfirmation valid = confirmations
                .findByProjectIdAndMonth(project.getId(), month)
                .filter(found -> found.covers(hours))
                .orElse(null);
        ConfirmationStatus status = valid == null ? null : valid.getStatus();
        HoursConfirmationResponse response = new HoursConfirmationResponse(
                project.getId(),
                name(project),
                month,
                hours.stream().map(ConfirmedHours::getHours).reduce(BigDecimal.ZERO, BigDecimal::add),
                status,
                valid == null ? null : valid.getContactName(),
                valid == null ? null : valid.getContactEmail(),
                valid == null ? null : valid.getSentAt(),
                valid == null ? null : valid.getAnsweredBy(),
                valid == null ? null : valid.getNote(),
                valid == null ? null : link(valid));
        return new State(response, hold(status));
    }

    private static @Nullable BillingHold hold(@Nullable ConfirmationStatus status) {
        if (status == null) {
            return BillingHold.CONFIRMATION_NEEDED;
        }
        return switch (status) {
            case SENT -> BillingHold.CONFIRMATION_PENDING;
            case DISPUTED -> BillingHold.HOURS_DISPUTED;
            case CONFIRMED -> null;
        };
    }

    void ask(Project project, ClientCompany client, ConfirmationRequest request) {
        LocalDate month = request.month().withDayOfMonth(1);
        List<ConfirmedHours> hours = approved(project, month);
        if (hours.isEmpty()) {
            throw new BusinessRuleException(
                    ConsultingErrorCode.INVALID_INVOICE, "In questo mese non ci sono ore approvate da confermare");
        }
        HoursConfirmation confirmation = confirmations
                .findByProjectIdAndMonth(project.getId(), month)
                .orElseGet(() -> new HoursConfirmation(project.getId(), month));
        confirmation.ask(
                RandomCodes.secret(),
                request.contactName().trim(),
                request.contactEmail().trim(),
                hours,
                clock.instant());
        HoursConfirmation saved = confirmations.saveAndFlush(confirmation);
        String company = offerMails.companyName();
        String what = "le ore di " + MONTH.format(month) + " della commessa " + name(project);
        String link = link(saved);
        String body = "Buongiorno " + saved.getContactName() + ",\n\nin allegato trova " + what + ".\n"
                + (link == null
                        ? "\nPuo' confermarle rispondendo a " + company + ".\n"
                        : "\nPer controllarle e confermarle:\n" + link + "\n")
                + "\n" + company;
        queue(
                saved,
                project,
                client,
                List.of(saved.getContactEmail()),
                "Ore di " + MONTH.format(month) + " da confermare - " + company,
                body);
    }

    /** Avvisa l'azienda della risposta. */
    void announce(HoursConfirmation confirmation, Project project, ClientCompany client) {
        String email = settings.current().getNotificationEmail();
        boolean confirmed = confirmation.getStatus() == ConfirmationStatus.CONFIRMED;
        String subject = client.getName() + (confirmed ? " ha confermato" : " non ha confermato") + " le ore di "
                + MONTH.format(confirmation.getMonth());
        String body = subject + ", commessa " + name(project) + ".\nHa risposto: " + confirmation.getAnsweredBy()
                + ".\n"
                + (confirmation.getNote() == null ? "" : "Cosa non torna: " + confirmation.getNote() + "\n")
                + (confirmed
                        ? "\nOra si possono fatturare, in Consulenza, Fatture.\n"
                        : "\nPer correggerle il responsabile le rimanda indietro da Approvazioni.\n");
        queue(confirmation, project, client, email == null ? users.adminEmails() : List.of(email), subject, body);
    }

    private void queue(
            HoursConfirmation confirmation,
            Project project,
            ClientCompany client,
            List<String> recipients,
            String subject,
            String body) {
        byte[] pdf = HoursPdf.write(
                confirmation,
                new HoursPdf.Header(
                        offerMails.companyName(), settings.current().getLetterhead(), client.getName(), name(project)));
        mails.queue(new FileMail(
                TenantContext.require(),
                confirmation.getId(),
                recipients,
                subject,
                body,
                "ore-" + project.getNumber() + "-"
                        + confirmation.getMonth().toString().substring(0, 7) + ".pdf",
                "application/pdf",
                pdf));
    }

    /** Ore approvate della commessa nel mese, giorno per giorno; canoni e importi a corpo non contano. */
    List<ConfirmedHours> approved(Project project, LocalDate month) {
        Map<UUID, ProjectLine> lines = project.getLines().stream()
                .filter(line -> line.getUnit() == WorkUnit.HOUR || line.getUnit() == WorkUnit.DAY)
                .collect(Collectors.toMap(ProjectLine::getId, Function.identity()));
        Map<UUID, String> names = consultants.names();
        return timesheets.hoursByDay(TimesheetStatus.APPROVED, month, lines.keySet()).stream()
                .map(row -> {
                    ProjectLine line = lines.get(row.getLineId());
                    return new ConfirmedHours(
                            row.getDayOn(),
                            line.getId(),
                            names.get(line.getEmployeeId()),
                            line.getDescription(),
                            row.getHours());
                })
                .toList();
    }

    static String name(Project project) {
        return project.getNumber() + " " + project.getTitle();
    }

    private @Nullable String link(HoursConfirmation confirmation) {
        return baseUrl.isBlank() ? null : baseUrl + "/ore/" + confirmation.getToken();
    }
}
