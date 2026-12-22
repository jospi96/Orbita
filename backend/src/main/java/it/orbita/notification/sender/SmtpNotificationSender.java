package it.orbita.notification.sender;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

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
        try {
            if (message.attachment() == null) {
                sendText(message);
            } else {
                sendWithFile(message, message.attachment());
            }
        } catch (MailException | MessagingException e) {
            throw new NotificationDeliveryException("Email non inviata: " + e.getMessage(), e);
        }
    }

    private void sendText(OutgoingMessage message) {
        SimpleMailMessage email = new SimpleMailMessage();
        email.setFrom(from);
        email.setTo(message.recipient().email());
        email.setSubject(message.subject());
        email.setText(message.body());
        mail.send(email);
    }

    private void sendWithFile(OutgoingMessage message, OutgoingMessage.File file) throws MessagingException {
        MimeMessage email = mail.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(email, true, StandardCharsets.UTF_8.name());
        helper.setFrom(from);
        helper.setTo(Objects.requireNonNull(message.recipient().email()));
        helper.setSubject(Objects.requireNonNull(message.subject()));
        helper.setText(Objects.requireNonNull(message.body()));
        helper.addAttachment(file.name(), new ByteArrayResource(file.content()), file.mediaType());
        mail.send(email);
    }
}
