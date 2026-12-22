package it.orbita.notification.sender;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import it.orbita.notification.model.NotificationTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class SmtpNotificationSenderTest {

    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final SmtpNotificationSender sender = new SmtpNotificationSender(mail, "negozio@example.com");

    @Test
    void sendsTheTextToTheRecipient() {
        sender.send(message("Ciao Anna"));

        var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getFrom()).isEqualTo("negozio@example.com");
        assertThat(sent.getValue().getTo()).containsExactly("anna@example.com");
        assertThat(sent.getValue().getText()).isEqualTo("Ciao Anna");
    }

    @Test
    void remindersWithoutTextAreOnlyLogged() {
        sender.send(message(null));

        verifyNoInteractions(mail);
    }

    @Test
    void aRefusedEmailIsADeliveryError() {
        doThrow(new MailSendException("rifiutata")).when(mail).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> sender.send(message("Ciao"))).isInstanceOf(NotificationDeliveryException.class);
    }

    private static OutgoingMessage message(String body) {
        return new OutgoingMessage(
                UUID.randomUUID(),
                UUID.randomUUID(),
                NotificationTemplate.DIRECT_MESSAGE,
                null,
                new OutgoingMessage.Recipient("Anna", "anna@example.com", null),
                "Ordine",
                body);
    }
}
