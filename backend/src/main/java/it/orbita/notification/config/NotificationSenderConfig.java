package it.orbita.notification.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

import it.orbita.customer.model.ContactChannel;
import it.orbita.notification.sender.LoggingNotificationSender;
import it.orbita.notification.sender.NotificationSender;
import it.orbita.notification.sender.SmtpNotificationSender;

/**
 * Canali attivi. L'email parte via SMTP se {@code ORBITA_SMTP_HOST} e' impostato, altrimenti si scrive
 * solo nel log come per Telegram.
 */
@Configuration(proxyBeanMethods = false)
class NotificationSenderConfig {

    @Bean
    NotificationSender emailSender(
            ObjectProvider<JavaMailSender> mail,
            @Value("${spring.mail.host:}") String host,
            @Value("${orbita.notifications.mail-from:}") String from) {
        JavaMailSender sender = host.isBlank() ? null : mail.getIfAvailable();
        if (sender == null) {
            return new LoggingNotificationSender(ContactChannel.EMAIL);
        }
        if (from.isBlank()) {
            throw new IllegalStateException(
                    "Con ORBITA_SMTP_HOST serve anche ORBITA_MAIL_FROM, il mittente delle email");
        }
        return new SmtpNotificationSender(sender, from);
    }

    @Bean
    NotificationSender telegramSender() {
        return new LoggingNotificationSender(ContactChannel.TELEGRAM);
    }
}
