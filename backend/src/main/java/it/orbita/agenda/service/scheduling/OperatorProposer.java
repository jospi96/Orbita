package it.orbita.agenda.service.scheduling;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import it.orbita.agenda.entity.Operator;

/**
 * Sceglie gli operatori da proporre al cliente (RF-11, RF-12): solo quelli attivi, prenotabili
 * online, nella sede e con TUTTE le competenze richieste, ordinati per priorita'.
 * I primi N sono "proposti", gli altri finiscono nella tendina con ricerca.
 */
public final class OperatorProposer {

    /** Esito della proposta. */
    public record Proposal(List<Operator> proposed, List<Operator> others) {}

    private static final Comparator<Operator> BY_PRIORITY =
            Comparator.comparingInt(Operator::getPriority).thenComparing(Operator::getDisplayName);

    private OperatorProposer() {}

    public static List<Operator> eligible(
            Collection<Operator> operators, UUID locationId, Collection<UUID> requiredSkills) {
        return operators.stream()
                .filter(Operator::isBookableOnline)
                .filter(operator -> operator.canServe(locationId, requiredSkills))
                .sorted(BY_PRIORITY)
                .toList();
    }

    public static Proposal propose(
            Collection<Operator> operators, UUID locationId, Collection<UUID> requiredSkills, int proposedCount) {
        List<Operator> eligible = eligible(operators, locationId, requiredSkills);
        int cut = Math.min(Math.max(proposedCount, 0), eligible.size());
        return new Proposal(eligible.subList(0, cut), eligible.subList(cut, eligible.size()));
    }
}
