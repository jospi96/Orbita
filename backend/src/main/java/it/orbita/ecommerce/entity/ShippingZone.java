package it.orbita.ecommerce.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Zona di spedizione: un gruppo di paesi (codici ISO a due lettere) con le sue tariffe. Una zona
 * "tutti gli altri paesi" raccoglie i paesi che non stanno in nessun'altra zona attiva.
 */
@Entity
@Table(name = "shop_shipping_zone")
public class ShippingZone extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private int position;

    @Column(name = "all_other_countries", nullable = false)
    private boolean allOtherCountries;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_shipping_zone_country", joinColumns = @JoinColumn(name = "zone_id"))
    @Column(name = "country", nullable = false, length = 2)
    private Set<String> countries = new LinkedHashSet<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "zone_id", nullable = false)
    private List<ShippingRate> rates = new ArrayList<>();

    protected ShippingZone() {}

    public ShippingZone(String name, int position, boolean allOtherCountries, boolean active, Set<String> countries) {
        update(name, position, allOtherCountries, active, countries);
    }

    public void update(String name, int position, boolean allOtherCountries, boolean active, Set<String> countries) {
        if (!allOtherCountries && countries.isEmpty()) {
            throw new DomainValidationException("Una zona ha almeno un paese, oppure vale per tutti gli altri paesi");
        }
        for (String country : countries) {
            if (country == null || !country.matches("[A-Z]{2}")) {
                throw new DomainValidationException("Codice paese non valido: " + country);
            }
        }
        this.name = Strings.requireText(name, "Nome della zona");
        this.position = position;
        this.allOtherCountries = allOtherCountries;
        this.active = active;
        this.countries.clear();
        if (!allOtherCountries) {
            this.countries.addAll(countries);
        }
    }

    public boolean covers(String country) {
        return active && (allOtherCountries || countries.contains(country));
    }

    public String getName() {
        return name;
    }

    public int getPosition() {
        return position;
    }

    public boolean isAllOtherCountries() {
        return allOtherCountries;
    }

    public boolean isActive() {
        return active;
    }

    public Set<String> getCountries() {
        return Set.copyOf(countries);
    }

    /** Tariffe in ordine di posizione. */
    public List<ShippingRate> getRates() {
        return rates.stream()
                .sorted(Comparator.comparingInt(ShippingRate::getPosition))
                .toList();
    }

    /** Sostituisce le tariffe: quelle con lo stesso id si aggiornano, le altre si aggiungono o si tolgono. */
    public void replaceRates(List<ShippingRate> keep) {
        rates.retainAll(keep);
        for (ShippingRate rate : keep) {
            if (!rates.contains(rate)) {
                rates.add(rate);
            }
        }
    }
}
