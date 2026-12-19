package it.crm.tenant;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import it.crm.shared.tenancy.TenantScopedEntity;

/** Sede del tenant. */
@Entity
@Table(name = "location")
public class Location extends TenantScopedEntity {

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 300)
    private String address;

    @Column(name = "time_zone", nullable = false, length = 50)
    private String timeZone = "Europe/Rome";

    @ElementCollection
    @CollectionTable(name = "opening_hours", joinColumns = @JoinColumn(name = "location_id"))
    private List<OpeningHours> openingHours = new ArrayList<>();

    protected Location() {
    }

    public Location(String name, String address) {
        this.name = name;
        this.address = address;
    }

    public void replaceOpeningHours(List<OpeningHours> hours) {
        openingHours.clear();
        openingHours.addAll(hours);
    }

    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getTimeZone() { return timeZone; }
    public List<OpeningHours> getOpeningHours() { return List.copyOf(openingHours); }
}
