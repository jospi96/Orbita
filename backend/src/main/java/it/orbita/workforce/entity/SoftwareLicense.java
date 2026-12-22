package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;
import it.orbita.workforce.exception.WorkforceErrorCode;

/** Licenza software con i posti comprati e la data del prossimo rinnovo. */
@Entity
@Table(name = "workforce_license")
public class SoftwareLicense extends TenantScopedEntity {

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 200)
    private @Nullable String supplier;

    @Column(nullable = false)
    private int seats;

    /** Costo di un posto per tutta la durata, in euro. */
    @Column(name = "seat_cost", precision = 10, scale = 2)
    private @Nullable BigDecimal seatCost;

    /** Nullo = non scade. */
    @Column(name = "renews_on")
    private @Nullable LocalDate renewsOn;

    @Column(name = "renewal_months", nullable = false)
    private int renewalMonths = 12;

    @Column(length = 1000)
    private @Nullable String note;

    @Column(nullable = false)
    private boolean active = true;

    protected SoftwareLicense() {}

    public SoftwareLicense(String name) {
        this.name = Strings.requireText(name, "Nome della licenza");
    }

    public record Details(
            String name,
            @Nullable String supplier,
            int seats,
            @Nullable BigDecimal seatCost,
            @Nullable LocalDate renewsOn,
            int renewalMonths,
            @Nullable String note,
            boolean active) {}

    public void update(Details details) {
        name = Strings.requireText(details.name(), "Nome della licenza");
        supplier = Strings.trimToNull(details.supplier());
        seats = details.seats();
        seatCost = details.seatCost();
        renewsOn = details.renewsOn();
        renewalMonths = details.renewalMonths();
        note = Strings.trimToNull(details.note());
        active = details.active();
    }

    /** Sposta la scadenza avanti di un periodo. */
    public void renew() {
        if (renewsOn == null) {
            throw new InvalidStateException(
                    WorkforceErrorCode.LICENSE_WITHOUT_RENEWAL, "La licenza non ha una data di rinnovo");
        }
        renewsOn = renewsOn.plusMonths(renewalMonths);
    }

    public String getName() {
        return name;
    }

    public @Nullable String getSupplier() {
        return supplier;
    }

    public int getSeats() {
        return seats;
    }

    public @Nullable BigDecimal getSeatCost() {
        return seatCost;
    }

    public @Nullable LocalDate getRenewsOn() {
        return renewsOn;
    }

    public int getRenewalMonths() {
        return renewalMonths;
    }

    public @Nullable String getNote() {
        return note;
    }

    public boolean isActive() {
        return active;
    }
}
