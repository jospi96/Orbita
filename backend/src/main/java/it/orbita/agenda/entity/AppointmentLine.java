package it.orbita.agenda.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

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

    protected AppointmentLine() {}

    public AppointmentLine(UUID serviceId, String serviceName, int durationMinutes, BigDecimal price) {
        this.serviceId = serviceId;
        this.serviceName = serviceName;
        this.durationMinutes = durationMinutes;
        this.price = price;
    }

    /** Fotografa il servizio del catalogo nel momento della prenotazione. */
    public static AppointmentLine of(ServiceOffering service) {
        return new AppointmentLine(
                service.getId(), service.getName(), service.totalDurationMinutes(), service.getPrice());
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
