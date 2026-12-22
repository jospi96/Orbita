package it.orbita.notification.sender;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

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
import static org.mockito.Mockito.when;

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
    void sendsTheAttachedFile() throws Exception {
        when(mail.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        var file = new OutgoingMessage.File("vendite.csv", "text/csv", "a;b".getBytes(StandardCharsets.UTF_8));

        sender.send(message("In allegato il report", file));

        var sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getAllRecipients()[0]).hasToString("anna@example.com");
        var parts = (MimeMultipart) sent.getValue().getContent();
        assertThat(parts.getBodyPart(1).getFileName()).isEqualTo("vendite.csv");
        assertThat(parts.getBodyPart(1).getInputStream()).hasContent("a;b");
    }

    @Test
    void sendsHtmlWithTheOneClickUnsubscribeHeaders() throws Exception {
        when(mail.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        var html = new OutgoingMessage.Html("<p>Ciao</p>", "https://negozio.example/u");

        sender.send(message("Ciao", null, html));

        var sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail).send(sent.capture());
        assertThat(sent.getValue().getHeader("List-Unsubscribe")).containsExactly("<https://negozio.example/u>");
        assertThat(sent.getValue().getHeader("List-Unsubscribe-Post")).containsExactly("List-Unsubscribe=One-Click");
    }

    @Test
    void anEmailWithoutTextIsADeliveryError() {
        assertThatThrownBy(() -> sender.send(message(null))).isInstanceOf(NotificationDeliveryException.class);

        verifyNoInteractions(mail);
    }

    @Test
    void aRefusedEmailIsADeliveryError() {
        doThrow(new MailSendException("rifiutata")).when(mail).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> sender.send(message("Ciao"))).isInstanceOf(NotificationDeliveryException.class);
    }

    private static OutgoingMessage message(String body) {
        return message(body, null);
    }

    private static OutgoingMessage message(String body, OutgoingMessage.File file) {
        return message(body, file, null);
    }

    private static OutgoingMessage message(String body, OutgoingMessage.File file, OutgoingMessage.Html html) {
        return new OutgoingMessage(
                UUID.randomUUID(),
                UUID.randomUUID(),
                NotificationTemplate.DIRECT_MESSAGE,
                null,
                new OutgoingMessage.Recipient("Anna", "anna@example.com", null),
                "Ordine",
                body,
                file,
                html);
    }
}
