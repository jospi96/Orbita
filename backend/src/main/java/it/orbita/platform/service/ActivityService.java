package it.orbita.platform.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.platform.dto.ActivityResponse;
import it.orbita.shared.activity.ActivityRecorded;

/** Registro delle attività amministrative. */
public interface ActivityService {

    /** Salva l'attività con l'utente della richiesta corrente ("sistema" fuori da una richiesta). */
    void record(ActivityRecorded activity);

    /** Attività piu' recenti, al massimo {@code limit}, eventualmente di un solo salone. */
    List<ActivityResponse> latest(@Nullable UUID tenantId, int limit);
}
