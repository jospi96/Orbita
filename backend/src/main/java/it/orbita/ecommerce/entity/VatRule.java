package it.orbita.ecommerce.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.VatTreatment;
import it.orbita.shared.entity.TenantScopedEntity;

/** Regola IVA per un paese di destinazione, o per tutti quelli senza una regola propria. */
@Entity
@Table(name = "shop_vat_rule")
public class VatRule extends TenantScopedEntity {

    /** Codice ISO del paese; nullo = tutti gli altri paesi esteri. */
    @Column(length = 2, updatable = false)
    private @Nullable String country;

    @Enumerated(EnumType.STRING)
    @Column(name = "consumer_treatment", nullable = false, length = 20)
    private VatTreatment consumerTreatment;

    @Column(name = "standard_rate", precision = 5, scale = 2)
    private @Nullable BigDecimal standardRate;

    /** Aliquota ridotta del paese, per i prodotti che in Italia hanno un'aliquota ridotta. */
    @Column(name = "reduced_rate", precision = 5, scale = 2)
    private @Nullable BigDecimal reducedRate;

    @Column(name = "consumer_nature", length = 4)
    private @Nullable String consumerNature;

    @Column(name = "consumer_note", length = 100)
    private @Nullable String consumerNote;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_treatment", nullable = false, length = 20)
    private VatTreatment businessTreatment;

    @Column(name = "business_nature", length = 4)
    private @Nullable String businessNature;

    @Column(name = "business_note", length = 100)
    private @Nullable String businessNote;

    protected VatRule() {}

    public VatRule(@Nullable String country, Consumer consumer, Business business) {
        this.country = country;
        this.consumerTreatment = consumer.treatment();
        this.standardRate = consumer.standardRate();
        this.reducedRate = consumer.reducedRate();
        this.consumerNature = consumer.nature();
        this.consumerNote = consumer.note();
        this.businessTreatment = business.treatment();
        this.businessNature = business.nature();
        this.businessNote = business.note();
    }

    /** Trattamento delle vendite ai privati. */
    public record Consumer(
            VatTreatment treatment,
            @Nullable BigDecimal standardRate,
            @Nullable BigDecimal reducedRate,
            @Nullable String nature,
            @Nullable String note) {}

    /** Trattamento delle vendite a chi ha una partita IVA del paese. */
    public record Business(
            VatTreatment treatment,
            @Nullable String nature,
            @Nullable String note) {}

    public @Nullable String getCountry() {
        return country;
    }

    public Consumer getConsumer() {
        return new Consumer(consumerTreatment, standardRate, reducedRate, consumerNature, consumerNote);
    }

    public Business getBusiness() {
        return new Business(businessTreatment, businessNature, businessNote);
    }
}
