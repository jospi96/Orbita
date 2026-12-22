package it.orbita.consulting.service.impl;

import java.time.Clock;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import it.orbita.consulting.dao.HoursConfirmationRepository;
import it.orbita.consulting.dao.ProjectRepository;
import it.orbita.consulting.dto.HoursAnswerRequest;
import it.orbita.consulting.dto.PublicHoursResponse;
import it.orbita.consulting.entity.HoursConfirmation;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.service.PublicHoursService;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

/** Come per le offerte: prima si cerca il link in tutte le aziende, poi si lavora solo nella sua. */
@Service
class PublicHoursServiceImpl implements PublicHoursService {

    private final HoursConfirmationRepository confirmations;
    private final HoursConfirmationServiceImpl hours;
    private final ProjectRepository projects;
    private final ClientCompanyServiceImpl clients;
    private final OfferMailServiceImpl mails;
    private final TenantStatus tenantStatus;
    private final TenantTransactions transactions;
    private final Clock clock;

    PublicHoursServiceImpl(
            HoursConfirmationRepository confirmations,
            HoursConfirmationServiceImpl hours,
            ProjectRepository projects,
            ClientCompanyServiceImpl clients,
            OfferMailServiceImpl mails,
            TenantStatus tenantStatus,
            TenantTransactions transactions,
            Clock clock) {
        this.confirmations = confirmations;
        this.hours = hours;
        this.projects = projects;
        this.clients = clients;
        this.mails = mails;
        this.tenantStatus = tenantStatus;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public PublicHoursResponse get(String token) {
        return withConfirmation(token, this::toResponse);
    }

    @Override
    public PublicHoursResponse answer(String token, HoursAnswerRequest request) {
        return withConfirmation(token, confirmation -> {
            Project project = project(confirmation);
            if (!confirmation.covers(hours.approved(project, confirmation.getMonth()))) {
                throw new InvalidStateException(
                        ConsultingErrorCode.HOURS_CHANGED,
                        "Le ore sono state corrette dopo questa richiesta: ne arrivera' una nuova");
            }
            confirmation.answer(request.confirmed(), request.name().trim(), request.note(), clock.instant());
            hours.announce(confirmation, project, clients.require(project.getClientId()));
            return toResponse(confirmation);
        });
    }

    private <T> T withConfirmation(String token, Function<HoursConfirmation, T> action) {
        Object[] place = transactions.acrossTenants(() -> confirmations.locate(token)).stream()
                .findFirst()
                .filter(row -> tenantStatus.isActive((UUID) row[0]))
                .orElseThrow(PublicHoursServiceImpl::notAvailable);
        return transactions.inTenant(
                (UUID) place[0],
                () -> confirmations
                        .lockById((UUID) place[1])
                        .filter(found -> found.getToken().equals(token))
                        .map(action)
                        .orElseThrow(PublicHoursServiceImpl::notAvailable));
    }

    private static ResourceNotFoundException notAvailable() {
        return new ResourceNotFoundException("Richiesta", "il link non e' piu' valido");
    }

    private Project project(HoursConfirmation confirmation) {
        return projects.findById(confirmation.getProjectId()).orElseThrow();
    }

    private PublicHoursResponse toResponse(HoursConfirmation c) {
        Project project = project(c);
        return new PublicHoursResponse(
                mails.companyName(),
                clients.require(project.getClientId()).getName(),
                HoursConfirmationServiceImpl.name(project),
                c.getMonth(),
                c.getContactName(),
                c.getStatus(),
                c.getAnsweredBy(),
                c.getNote(),
                c.getRows().stream()
                        .map(row -> new PublicHoursResponse.HoursRow(
                                row.getDay(), row.getEmployeeName(), row.getDescription(), row.getHours()))
                        .toList(),
                c.total());
    }
}
