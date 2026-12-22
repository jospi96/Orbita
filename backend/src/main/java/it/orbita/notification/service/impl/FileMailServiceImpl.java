package it.orbita.notification.service.impl;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.model.ContactChannel;
import it.orbita.notification.dao.NotificationRepository;
import it.orbita.notification.dto.FileMail;
import it.orbita.notification.entity.Attachment;
import it.orbita.notification.entity.Notification;
import it.orbita.notification.service.FileMailService;

@Service
@Transactional
class FileMailServiceImpl implements FileMailService {

    private final NotificationRepository notifications;
    private final Clock clock;

    FileMailServiceImpl(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public void queue(FileMail mail) {
        for (String email : mail.recipients()) {
            Notification notification = Notification.direct(
                    mail.tenantId(),
                    mail.referenceId(),
                    ContactChannel.EMAIL,
                    new Notification.Recipient(email, email, null),
                    mail.subject(),
                    mail.body(),
                    clock.instant());
            notification.attach(new Attachment(mail.fileName(), mail.mediaType(), mail.content()));
            notifications.save(notification);
        }
    }
}
