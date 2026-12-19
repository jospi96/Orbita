package it.orbita.agenda.service.scheduling;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import it.orbita.agenda.entity.Operator;

import static org.assertj.core.api.Assertions.assertThat;

class OperatorProposerTest {

    private final UUID location = UUID.randomUUID();
    private final UUID cut = UUID.randomUUID();
    private final UUID color = UUID.randomUUID();

    @Test
    void proposesOnlyOperatorsWithAllSkillsOrderedByPriority() {
        var anna = operator("Anna", 2, cut, color);
        var bruno = operator("Bruno", 1, cut);
        var carla = operator("Carla", 1, cut, color);
        var dario = operator("Dario", 3, cut, color);
        var elena = operator("Elena", 4, cut, color);

        var proposal =
                OperatorProposer.propose(List.of(anna, bruno, carla, dario, elena), location, Set.of(cut, color), 3);

        assertThat(proposal.proposed()).extracting(Operator::getDisplayName).containsExactly("Carla", "Anna", "Dario");
        assertThat(proposal.others()).extracting(Operator::getDisplayName).containsExactly("Elena");
    }

    @Test
    void excludesOperatorsOfOtherLocations() {
        var elsewhere = new Operator("Fabio", 1, Set.of(UUID.randomUUID()));
        elsewhere.addSkills(Set.of(cut));

        assertThat(OperatorProposer.eligible(List.of(elsewhere), location, Set.of(cut)))
                .isEmpty();
    }

    @Test
    void negativeProposedCountProposesNobody() {
        var proposal = OperatorProposer.propose(List.of(operator("Anna", 1, cut)), location, Set.of(cut), -1);

        assertThat(proposal.proposed()).isEmpty();
        assertThat(proposal.others()).hasSize(1);
    }

    private Operator operator(String name, int priority, UUID... skills) {
        var operator = new Operator(name, priority, Set.of(location));
        operator.addSkills(Set.of(skills));
        return operator;
    }
}
