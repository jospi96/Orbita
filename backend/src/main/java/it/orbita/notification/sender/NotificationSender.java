package it.orbita.notification.sender;

import it.orbita.customer.model.ContactChannel;

/** Adattatore per un canale. Implementazioni previste: email (SMTP), Telegram Bot API, WhatsApp Cloud API. */
public interface NotificationSender {

    ContactChannel channel();

    /**
     * Invia il messaggio.
     *
     * @throws NotificationDeliveryException se il canale rifiuta o non raggiunge il destinatario
     */
    void send(OutgoingMessage message);
}
