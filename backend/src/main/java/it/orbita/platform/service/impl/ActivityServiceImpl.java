package it.orbita.platform.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.platform.dao.ActivityEntryRepository;
import it.orbita.platform.dto.ActivityResponse;
import it.orbita.platform.entity.ActivityEntry;
import it.orbita.platform.service.ActivityService;
import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.security.CurrentUser;

/** Registra le modifiche degli amministratori con l'autore preso dal token. */
@Service
@Transactional(readOnly = true)
class ActivityServiceImpl implements ActivityService {

    private static final int MAX_LIMIT = 500;
    private static final String SYSTEM = "Sistema";

    private final ActivityEntryRepository entries;
    private final Clock clock;

    ActivityServiceImpl(ActivityEntryRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(ActivityRecorded activity) {
        entries.save(new ActivityEntry(
                clock.instant(),
                CurrentUser.id().orElse(null),
                CurrentUser.displayName().orElse(SYSTEM),
                activity.tenantId(),
                activity.action(),
                activity.summary()));
    }

    @Override
    public List<ActivityResponse> latest(@Nullable UUID tenantId, int limit) {
        PageRequest page = PageRequest.of(0, Math.clamp(limit, 1, MAX_LIMIT));
        List<ActivityEntry> found = tenantId == null
                ? entries.findAllByOrderByOccurredAtDesc(page)
                : entries.findByTenantIdOrderByOccurredAtDesc(tenantId, page);
        return found.stream()
                .map(entry -> new ActivityResponse(
                        entry.getId(),
                        entry.getOccurredAt(),
                        entry.getActorId(),
                        entry.getActorName(),
                        entry.getTenantId(),
                        entry.getAction(),
                        entry.getSummary()))
                .toList();
    }
}
