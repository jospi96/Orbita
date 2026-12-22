package it.orbita.agenda.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Dati da operatore di un utente che lavora in agenda.
 *
 * @param operatorId operatore gia' in agenda, senza account, da collegare all'utente; ignorato se
 *     l'utente ne ha gia' uno
 * @param displayName nome mostrato in agenda e ai clienti; vuoto = quello dell'utente
 * @param shiftsFromOpeningHours crea i turni uguali agli orari della sede, se l'operatore non ne ha.
 *     Vale con una sede sola: con piu' sedi i turni vanno divisi a mano
 */
public record StaffProfileRequest(
        @Nullable UUID operatorId,
        @Nullable @Size(max = 100) String displayName,
        @NotEmpty Set<UUID> locationIds,
        Set<UUID> skillIds,
        boolean bookableOnline,

        @Nullable @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Colore non valido: usare il formato #RRGGBB")
        String color,

        boolean shiftsFromOpeningHours) {

    public StaffProfileRequest {
        locationIds = locationIds == null ? Set.of() : Set.copyOf(locationIds);
        skillIds = skillIds == null ? Set.of() : Set.copyOf(skillIds);
    }
}
