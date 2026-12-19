package it.crm.agenda.booking;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import it.crm.agenda.staff.Operator;

/**
 * Sceglie gli operatori da proporre al cliente (RF-11, RF-12): solo quelli attivi, prenotabili
 * online, nella sede e con TUTTE le competenze richieste, ordinati per priorita'.
 * I primi N sono "proposti", gli altri finiscono nella tendina con ricerca.
 */
public final class OperatorProposer {

    public record Proposal(List<Operator> proposed, List<Operator> others) {
    }

    private OperatorProposer() {
    }

    public static List<Operator> eligible(Collection<Operator> operators, UUID locationId, Collection<UUID> requiredSkills) {
        return operators.stream()
                .filter(Operator::isActive)
                .filter(Operator::isBookableOnline)
                .filter(o -> o.worksAt(locationId))
                .filter(o -> o.hasAllSkills(requiredSkills))
                .sorted(Comparator.comparingInt(Operator::getPriority).thenComparing(Operator::getDisplayName))
                .toList();
    }

    public static Proposal propose(Collection<Operator> operators, UUID locationId, Collection<UUID> requiredSkills,
            int proposedCount) {
        List<Operator> eligible = eligible(operators, locationId, requiredSkills);
        int cut = Math.min(proposedCount, eligible.size());
        return new Proposal(eligible.subList(0, cut), eligible.subList(cut, eligible.size()));
    }
}
