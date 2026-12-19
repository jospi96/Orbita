/**
 * Core - Notifiche: coda di messaggi programmati (email, Telegram, WhatsApp) generati dagli eventi
 * dei moduli. I canali sono intercambiabili tramite {@link it.orbita.notification.sender.NotificationSender}.
 */
@ApplicationModule(displayName = "Notifiche")
package it.orbita.notification;

import org.springframework.modulith.ApplicationModule;
