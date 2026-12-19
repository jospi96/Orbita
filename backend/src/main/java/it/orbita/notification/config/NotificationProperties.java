package it.orbita.notification.config;

import java.time.Duration;
import java.time.LocalTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configurazione delle notifiche ({@code orbita.notifications.*}).
 *
 * @param dispatchDelay intervallo tra due invii della coda
 * @param dayReminderTime ora locale (della sede) del promemoria del giorno stesso
 */
@ConfigurationProperties("orbita.notifications")
public record NotificationProperties(
        @DefaultValue("PT1M") Duration dispatchDelay,
        @DefaultValue("08:00") LocalTime dayReminderTime) {}
