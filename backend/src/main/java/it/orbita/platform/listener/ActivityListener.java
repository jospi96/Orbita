package it.orbita.platform.listener;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import it.orbita.platform.service.ActivityService;
import it.orbita.shared.activity.ActivityRecorded;

/**
 * Salva le attività nella stessa transazione e nello stesso thread di chi le pubblica: cosi'
 * l'utente della richiesta e' ancora noto e la riga sparisce se l'operazione fallisce.
 */
@Component
class ActivityListener {

    private final ActivityService activities;

    ActivityListener(ActivityService activities) {
        this.activities = activities;
    }

    @EventListener
    void on(ActivityRecorded activity) {
        activities.record(activity);
    }
}
