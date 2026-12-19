package it.crm.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import it.crm.customer.ContactChannel;
import it.crm.customer.Customer;

/**
 * Sender provvisori che scrivono solo nel log.
 * TODO: sostituire con SMTP (spring-boot-starter-mail) e Telegram Bot API.
 */
@Configuration
class LoggingSenders {

    private static final Logger log = LoggerFactory.getLogger(LoggingSenders.class);

    @Bean
    NotificationSender emailSender() {
        return logging(ContactChannel.EMAIL);
    }

    @Bean
    NotificationSender telegramSender() {
        return logging(ContactChannel.TELEGRAM);
    }

    private static NotificationSender logging(ContactChannel channel) {
        return new NotificationSender() {
            @Override
            public ContactChannel channel() {
                return channel;
            }

            @Override
            public void send(Notification n, Customer c) {
                log.info("[{}] {} -> {} {} (appuntamento {})", channel, n.getTemplate(), c.getFirstName(),
                        c.getLastName(), n.getAppointmentId());
            }
        };
    }
}
