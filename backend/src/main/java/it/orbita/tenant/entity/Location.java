package it.orbita.tenant.entity;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Sede del tenant, con fuso orario e orari di apertura settimanali. */
@Entity
@Table(name = "location")
public class Location extends TenantScopedEntity {

    public static final String DEFAULT_TIME_ZONE = "Europe/Rome";

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 300)
    private String address;

    @Column(name = "time_zone", nullable = false, length = 50)
    private String timeZone = DEFAULT_TIME_ZONE;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "opening_hours", joinColumns = @JoinColumn(name = "location_id"))
    private List<OpeningHours> openingHours = new ArrayList<>();

    protected Location() {}

    public Location(String name, String address) {
        this.name = Strings.requireText(name, "Nome della sede");
        this.address = Strings.trimToNull(address);
    }

    public void replaceOpeningHours(List<OpeningHours> hours) {
        openingHours.clear();
        openingHours.addAll(hours);
    }

    public ZoneId zone() {
        return ZoneId.of(timeZone);
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public List<OpeningHours> getOpeningHours() {
        return List.copyOf(openingHours);
    }
}
