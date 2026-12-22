package it.orbita.notification.service.impl;

import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.model.ContactChannel;
import it.orbita.notification.dao.NotificationRepository;
import it.orbita.notification.dto.HtmlMail;
import it.orbita.notification.dto.MailOutcome;
import it.orbita.notification.entity.Notification;
import it.orbita.notification.model.NotificationStatus;
import it.orbita.notification.service.HtmlMailService;

@Service
@Transactional
class HtmlMailServiceImpl implements HtmlMailService {

    private final NotificationRepository notifications;
    private final Clock clock;

    HtmlMailServiceImpl(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public void queue(HtmlMail mail) {
        String name = mail.recipientName() == null ? mail.recipient() : mail.recipientName();
        Notification notification = Notification.direct(
                mail.tenantId(),
                mail.referenceId(),
                ContactChannel.EMAIL,
                new Notification.Recipient(name, mail.recipient(), null),
                mail.subject(),
                mail.text(),
                clock.instant());
        notification.useHtml(mail.html(), mail.unsubscribeUrl());
        notifications.save(notification);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, MailOutcome> outcomes(Collection<UUID> references) {
        if (references.isEmpty()) {
            return Map.of();
        }
        Map<UUID, MailOutcome> result = new HashMap<>();
        for (Object[] row : notifications.outcomes(references)) {
            long count = ((Number) row[2]).longValue();
            result.merge((UUID) row[0], outcome((NotificationStatus) row[1], count), HtmlMailServiceImpl::sum);
        }
        return result;
    }

    private static MailOutcome outcome(NotificationStatus status, long count) {
        return switch (status) {
            case PENDING -> new MailOutcome(count, 0, 0);
            case SENT -> new MailOutcome(0, count, 0);
            case FAILED, CANCELLED -> new MailOutcome(0, 0, count);
        };
    }

    private static MailOutcome sum(MailOutcome a, MailOutcome b) {
        return new MailOutcome(a.pending() + b.pending(), a.sent() + b.sent(), a.failed() + b.failed());
    }
}
