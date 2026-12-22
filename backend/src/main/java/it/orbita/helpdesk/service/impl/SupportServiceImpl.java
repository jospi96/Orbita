package it.orbita.helpdesk.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

/** Assistenza nel gestionale. La risposta arriva al cliente anche via email, nella lingua della richiesta. */
@Service
@Transactional(readOnly = true)
class SupportServiceImpl implements SupportService {

    private static final int MAX_PAGE_SIZE = 100;

    private final SupportRequestRepository requests;
    private final SupportMailServiceImpl mail;
    private final ActivityLog activities;
    private final Clock clock;

    SupportServiceImpl(
            SupportRequestRepository requests, SupportMailServiceImpl mail, ActivityLog activities, Clock clock) {
        this.requests = requests;
        this.mail = mail;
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
        mail.staffAnswered(request, message);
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
                        message.isFromStaff(),
                        message.isAutomatic(),
                        message.getAuthorName(),
                        message.getBody(),
                        message.getSentAt()))
                .toList();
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
                request.isGuest(),
                request.getCustomerName(),
                request.getCustomerEmail(),
                request.getCustomerPhone(),
                request.getOpenedAt(),
                request.getLastMessageAt(),
                request.getClosedAt(),
                messages(request));
    }
}
