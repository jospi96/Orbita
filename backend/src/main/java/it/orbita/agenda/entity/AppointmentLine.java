package it.orbita.agenda.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

import it.orbita.agenda.model.WorkSpan;

/** Servizio dentro un appuntamento: nome, prezzo e durata sono copiati al momento della prenotazione. */
@Embeddable
public class AppointmentLine {

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "service_name", nullable = false, length = 150)
    private String serviceName;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** Fasi in minuti, negative durante la posa (es. {@code 30,-30,15}); nulla se non c'e' posa. */
    @Column(length = 500)
    private @Nullable String phases;

    protected AppointmentLine() {}

    public AppointmentLine(UUID serviceId, String serviceName, int durationMinutes, BigDecimal price) {
        this.serviceId = serviceId;
        this.serviceName = serviceName;
        this.durationMinutes = durationMinutes;
        this.price = price;
    }

    /** Fotografa il servizio del catalogo nel momento della prenotazione. */
    public static AppointmentLine of(ServiceOffering service) {
        AppointmentLine line = new AppointmentLine(
                service.getId(), service.getName(), service.totalDurationMinutes(), service.getPrice());
        if (service.getPhases().stream().anyMatch(phase -> !phase.isOccupiesOperator())) {
            line.phases = service.getPhases().stream()
                    .map(phase -> String.valueOf(
                            phase.isOccupiesOperator() ? phase.getDurationMinutes() : -phase.getDurationMinutes()))
                    .collect(Collectors.joining(","));
        }
        return line;
    }

    /** Quando l'operatore e' occupato se i servizi si fanno uno dopo l'altro; i tratti vicini si uniscono. */
    public static List<WorkSpan> workSpans(List<AppointmentLine> lines) {
        List<WorkSpan> spans = new ArrayList<>();
        int offset = 0;
        for (AppointmentLine line : lines) {
            for (int minutes : line.signedPhases()) {
                int end = offset + Math.abs(minutes);
                if (minutes > 0) {
                    boolean joins = !spans.isEmpty() && spans.getLast().to() == offset;
                    int start = joins ? spans.removeLast().from() : offset;
                    spans.add(new WorkSpan(start, end));
                }
                offset = end;
            }
        }
        return spans;
    }

    private int[] signedPhases() {
        return phases == null
                ? new int[] {durationMinutes}
                : Arrays.stream(phases.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    public boolean hasPause() {
        return phases != null;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public String getServiceName() {
        return serviceName;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public BigDecimal getPrice() {
        return price;
    }
}
