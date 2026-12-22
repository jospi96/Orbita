package it.orbita.notification.sender;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import it.orbita.customer.model.ContactChannel;

/** Sender provvisorio che scrive solo nel log. Da sostituire con SMTP e Telegram Bot API. */
public final class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    private final ContactChannel channel;

    public LoggingNotificationSender(ContactChannel channel) {
        this.channel = channel;
    }

    @Override
    public ContactChannel channel() {
        return channel;
    }

    @Override
    public void send(OutgoingMessage message) {
        log.info(
                "[{}] {} -> {} ({})",
                channel,
                message.template(),
                message.recipient().name(),
                message.subject() == null ? "appuntamento " + message.appointmentId() : message.subject());
    }
}
