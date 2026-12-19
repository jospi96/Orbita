package it.orbita.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import it.orbita.customer.model.ContactChannel;
import it.orbita.notification.sender.LoggingNotificationSender;
import it.orbita.notification.sender.NotificationSender;

/** Canali attivi. Provvisori: scrivono solo nel log finche' non arrivano SMTP e Telegram. */
@Configuration(proxyBeanMethods = false)
class NotificationSenderConfig {

    @Bean
    NotificationSender emailSender() {
        return new LoggingNotificationSender(ContactChannel.EMAIL);
    }

    @Bean
    NotificationSender telegramSender() {
        return new LoggingNotificationSender(ContactChannel.TELEGRAM);
    }
}
