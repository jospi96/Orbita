package it.orbita.consulting.service.impl;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.entity.Project;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.identity.model.Permission;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.workforce.service.TeamService;

/** Offerte e commesse che chi ha fatto l'accesso puo' vedere: tutte, o quelle del suo gruppo. */
@Service
class ConsultingScopeServiceImpl {

    private final TeamService team;

    ConsultingScopeServiceImpl(TeamService team) {
        this.team = team;
    }

    /** Senza un utente (link del cliente, caricamenti) non c'e' un gruppo a cui limitarsi. */
    Scope current() {
        boolean all = CurrentUser.id().isEmpty() || CurrentUser.hasAuthority(Permission.CONSULTING_MANAGE.name());
        return all ? new Scope(null, Set.of()) : new Scope(team.me().id(), team.group());
    }

    /**
     * @param leader chi vede solo il suo gruppo; nullo = vede tutto
     */
    record Scope(@Nullable UUID leader, Set<UUID> group) {

        /** Una commessa e' del gruppo se la segue o ci lavora qualcuno del gruppo. */
        boolean includes(Project project) {
            return leader == null
                    || inGroup(project.getManagerId())
                    || project.getLines().stream().anyMatch(line -> inGroup(line.getEmployeeId()));
        }

        boolean includes(Offer offer) {
            return leader == null
                    || inGroup(offer.getManagerId())
                    || offer.getLines().stream().anyMatch(line -> inGroup(line.getEmployeeId()));
        }

        /** Responsabile da scrivere: chi ha un gruppo sceglie dentro quello, e se non sceglie e' lui. */
        @Nullable
        UUID manager(@Nullable UUID chosen) {
            if (leader == null) {
                return chosen;
            }
            if (chosen == null) {
                return leader;
            }
            if (!inGroup(chosen)) {
                throw new BusinessRuleException(
                        ConsultingErrorCode.OUT_OF_GROUP, "Il responsabile deve far parte del tuo gruppo");
            }
            return chosen;
        }

        boolean includesPerson(UUID employeeId) {
            return leader == null || group.contains(employeeId);
        }

        private boolean inGroup(@Nullable UUID employeeId) {
            return employeeId != null && group.contains(employeeId);
        }
    }
}
