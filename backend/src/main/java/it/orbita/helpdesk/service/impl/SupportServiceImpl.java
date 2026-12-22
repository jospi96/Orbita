package it.orbita.helpdesk.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.helpdesk.dao.SupportRequestRepository;
import it.orbita.helpdesk.dto.SupportMessageResponse;
import it.orbita.helpdesk.dto.SupportPageResponse;
import it.orbita.helpdesk.dto.SupportRequestResponse;
import it.orbita.helpdesk.dto.SupportSummaryResponse;
import it.orbita.helpdesk.entity.SupportRequest;
import it.orbita.helpdesk.model.SupportStatus;
import it.orbita.helpdesk.service.SupportService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;

/** Assistenza nel gestionale. La risposta arriva al cliente anche via email, nella lingua della richiesta. */
@Service
@Transactional(readOnly = true)
class SupportServiceImpl implements SupportService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String BUNDLE = "support-messages";

    private final SupportRequestRepository requests;
    private final TenantService tenants;
    private final ApplicationEventPublisher events;
    private final ActivityLog activities;
    private final Clock clock;

    SupportServiceImpl(
            SupportRequestRepository requests,
            TenantService tenants,
            ApplicationEventPublisher events,
            ActivityLog activities,
            Clock clock) {
        this.requests = requests;
        this.tenants = tenants;
        this.events = events;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public SupportPageResponse search(@Nullable SupportStatus status, int page, int size) {
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Page<SupportRequest> found = requests.search(status, PageRequest.of(Math.max(page, 0), safeSize));
        return new SupportPageResponse(
                found.getContent().stream()
                        .map(request -> new SupportSummaryResponse(
                                request.getId(),
                                request.getNumber(),
                                request.getTopic(),
                                request.getReferenceLabel(),
                                request.getSubject(),
                                request.getStatus(),
                                request.getCustomerName(),
                                request.getLastMessageAt()))
                        .toList(),
                found.getTotalElements(),
                found.getNumber(),
                safeSize,
                requests.countByStatus(SupportStatus.OPEN));
    }

    @Override
    public SupportRequestResponse get(UUID id) {
        return toResponse(requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Richiesta", id)));
    }

    @Override
    @Transactional
    public SupportRequestResponse answer(UUID id, String author, String message) {
        SupportRequest request = lock(id);
        request.staffAnswers(author, message, clock.instant());
        activities.record("SUPPORT_ANSWERED", "Risposta alla richiesta di assistenza " + request.getNumber());
        notifyCustomer(request, message.strip());
        return toResponse(request);
    }

    @Override
    @Transactional
    public SupportRequestResponse close(UUID id) {
        SupportRequest request = lock(id);
        request.close(clock.instant());
        activities.record("SUPPORT_CLOSED", "Chiusa la richiesta di assistenza " + request.getNumber());
        return toResponse(request);
    }

    @Override
    @Transactional
    public SupportRequestResponse reopen(UUID id) {
        SupportRequest request = lock(id);
        request.reopen();
        activities.record("SUPPORT_REOPENED", "Riaperta la richiesta di assistenza " + request.getNumber());
        return toResponse(request);
    }

    static List<SupportMessageResponse> messages(SupportRequest request) {
        return request.getMessages().stream()
                .map(message -> new SupportMessageResponse(
                        message.isFromStaff(), message.getAuthorName(), message.getBody(), message.getSentAt()))
                .toList();
    }

    /** L'email riporta l'inizio della risposta: la conversazione intera sta nell'area cliente. */
    private void notifyCustomer(SupportRequest request, String message) {
        ResourceBundle texts = ResourceBundle.getBundle(
                BUNDLE,
                Locale.of(request.getLanguage()),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        UUID tenant = TenantContext.require();
        String excerpt = message.length() > 2000 ? message.substring(0, 2000) + "…" : message;
        events.publishEvent(new CustomerMessageRequested(
                tenant,
                request.getId(),
                request.getCustomerName(),
                request.getCustomerEmail(),
                texts.getString("answer.subject").formatted(request.getNumber(), request.getSubject()),
                texts.getString("answer.body")
                        .formatted(
                                request.getCustomerName(),
                                request.getNumber(),
                                excerpt,
                                tenants.get(tenant).name())));
    }

    private SupportRequest lock(UUID id) {
        return requests.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Richiesta", id));
    }

    private static SupportRequestResponse toResponse(SupportRequest request) {
        return new SupportRequestResponse(
                request.getId(),
                request.getNumber(),
                request.getTopic(),
                request.getReferenceId(),
                request.getReferenceLabel(),
                request.getSubject(),
                request.getStatus(),
                request.getCustomerName(),
                request.getCustomerEmail(),
                request.getCustomerPhone(),
                request.getOpenedAt(),
                request.getLastMessageAt(),
                request.getClosedAt(),
                messages(request));
    }
}
