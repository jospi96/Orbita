package it.orbita.marketing.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.marketing.exception.MarketingErrorCode;
import it.orbita.marketing.model.CampaignStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;

/**
 * Newsletter di un'insegna. L'invio procede a blocchi: {@code lastContactId} dice a chi si e' arrivati,
 * cosi' un riavvio a meta' non scrive due volte alla stessa persona.
 */
@Entity
@Table(name = "marketing_campaign")
public class Campaign extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 150)
    private String subject;

    @Column(nullable = false, length = 10000)
    private String body;

    /** Solo gli iscritti di questa lingua; nullo = tutti. */
    @Column(length = 2)
    private @Nullable String language;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "marketing_campaign_product", joinColumns = @JoinColumn(name = "campaign_id"))
    @OrderColumn(name = "position")
    @Column(name = "product_id", nullable = false)
    private List<UUID> productIds = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CampaignStatus status = CampaignStatus.DRAFT;

    @Column(name = "scheduled_at")
    private @Nullable Instant scheduledAt;

    @Column(name = "started_at")
    private @Nullable Instant startedAt;

    @Column(name = "sent_at")
    private @Nullable Instant sentAt;

    @Column(name = "last_contact_id")
    private @Nullable UUID lastContactId;

    @Column(nullable = false)
    private int recipients;

    protected Campaign() {}

    public Campaign(UUID storefrontId, String subject, String body, @Nullable String language, List<UUID> products) {
        write(storefrontId, subject, body, language, products);
    }

    public void update(UUID storefrontId, String subject, String body, @Nullable String language, List<UUID> products) {
        require("modificare", CampaignStatus.DRAFT);
        write(storefrontId, subject, body, language, products);
    }

    private void write(UUID storefrontId, String subject, String body, @Nullable String language, List<UUID> products) {
        this.storefrontId = storefrontId;
        this.subject = subject;
        this.body = body;
        this.language = language;
        this.productIds.clear();
        this.productIds.addAll(products);
    }

    public void schedule(Instant at) {
        require("programmare", CampaignStatus.DRAFT);
        this.status = CampaignStatus.SCHEDULED;
        this.scheduledAt = at;
    }

    /** Prima dell'invio torna una bozza; durante l'invio si ferma e chi manca non la riceve. */
    public void cancel() {
        require("annullare", CampaignStatus.SCHEDULED, CampaignStatus.SENDING);
        if (status == CampaignStatus.SCHEDULED) {
            this.status = CampaignStatus.DRAFT;
            this.scheduledAt = null;
        } else {
            this.status = CampaignStatus.CANCELLED;
        }
    }

    public boolean isDue(Instant now) {
        return status == CampaignStatus.SENDING
                || status == CampaignStatus.SCHEDULED && scheduledAt != null && !scheduledAt.isAfter(now);
    }

    /** Segna un blocco messo in coda, fino a {@code lastContactId}. */
    public void advance(int queued, @Nullable UUID lastContactId, boolean finished, Instant now) {
        if (startedAt == null) {
            this.startedAt = now;
        }
        this.recipients += queued;
        if (lastContactId != null) {
            this.lastContactId = lastContactId;
        }
        this.status = finished ? CampaignStatus.SENT : CampaignStatus.SENDING;
        if (finished) {
            this.sentAt = now;
        }
    }

    public void requireDeletable() {
        require("eliminare", CampaignStatus.DRAFT, CampaignStatus.CANCELLED, CampaignStatus.SENT);
    }

    private void require(String action, CampaignStatus... allowed) {
        if (!Set.of(allowed).contains(status)) {
            throw new InvalidStateException(
                    MarketingErrorCode.CAMPAIGN_STATE, "La newsletter non si puo' " + action + " in questo stato");
        }
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public @Nullable String getLanguage() {
        return language;
    }

    public List<UUID> getProductIds() {
        return List.copyOf(productIds);
    }

    public CampaignStatus getStatus() {
        return status;
    }

    public @Nullable Instant getScheduledAt() {
        return scheduledAt;
    }

    public @Nullable Instant getStartedAt() {
        return startedAt;
    }

    public @Nullable Instant getSentAt() {
        return sentAt;
    }

    public @Nullable UUID getLastContactId() {
        return lastContactId;
    }

    public int getRecipients() {
        return recipients;
    }
}
