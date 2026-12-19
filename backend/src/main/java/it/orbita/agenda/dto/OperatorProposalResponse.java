package it.orbita.agenda.dto;

import java.util.List;

/** I primi operatori proposti (per priorita') e gli altri idonei, mostrati in una tendina con ricerca. */
public record OperatorProposalResponse(List<OperatorOption> proposed, List<OperatorOption> others) {}
