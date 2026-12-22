package it.orbita.notification.sender;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import it.orbita.customer.model.ContactChannel;

/**
 * Email via SMTP. Spedisce i messaggi che hanno gia' un testo; i promemoria dell'agenda, che non lo
 * hanno ancora, restano nel log come prima.
 */
public final class SmtpNotificationSender implements NotificationSender {

    private final JavaMailSender mail;
    private final String from;
    private final NotificationSender withoutText = new LoggingNotificationSender(ContactChannel.EMAIL);

    public SmtpNotificationSender(JavaMailSender mail, String from) {
        this.mail = mail;
        this.from = from;
    }

    @Override
    public ContactChannel channel() {
        return ContactChannel.EMAIL;
    }

    @Override
    public void send(OutgoingMessage message) {
        if (message.body() == null) {
            withoutText.send(message);
            return;
        }
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(from);
        email.setTo(message.recipient().email());
        email.setSubject(message.subject());
        email.setText(message.body());
        try {
            mail.send(email);
        } catch (MailException e) {
            throw new NotificationDeliveryException("Email non inviata: " + e.getMessage(), e);
        }
    }
}
