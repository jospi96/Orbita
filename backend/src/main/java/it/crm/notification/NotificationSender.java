package it.crm.notification;

import it.crm.customer.ContactChannel;
import it.crm.customer.Customer;

/** Adattatore per un canale. Implementazioni: email (SMTP), Telegram Bot API, WhatsApp Cloud API. */
public interface NotificationSender {

    ContactChannel channel();

    void send(Notification notification, Customer recipient);
}
