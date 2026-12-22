package it.orbita.marketing.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.marketing.dao.CampaignRepository;
import it.orbita.marketing.dao.MarketingContactRepository;
import it.orbita.marketing.dto.CampaignRequest;
import it.orbita.marketing.dto.CampaignResponse;
import it.orbita.marketing.dto.CampaignScheduleRequest;
import it.orbita.marketing.dto.MailPreview;
import it.orbita.marketing.entity.Campaign;
import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.exception.MarketingErrorCode;
import it.orbita.marketing.service.CampaignService;
import it.orbita.notification.dto.MailOutcome;
import it.orbita.notification.service.HtmlMailService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class CampaignServiceImpl implements CampaignService {

    private static final Logger LOG = LoggerFactory.getLogger(CampaignServiceImpl.class);
    private static final int MAX_LIST = 200;

    private final CampaignRepository campaigns;
    private final MarketingContactRepository contacts;
    private final MarketingMailServiceImpl mails;
    private final MarketingSettingsServiceImpl settings;
    private final HtmlMailService mailbox;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final ActivityLog activities;
    private final Clock clock;
    private final int batchSize;

    /** @param batchSize email per giro: poche, cosi' gli avvisi degli ordini non aspettano la newsletter */
    CampaignServiceImpl(
            CampaignRepository campaigns,
            MarketingContactRepository contacts,
            MarketingMailServiceImpl mails,
            MarketingSettingsServiceImpl settings,
            HtmlMailService mailbox,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            ActivityLog activities,
            Clock clock,
            @Value("${orbita.marketing.batch-size:50}") int batchSize) {
        this.campaigns = campaigns;
        this.contacts = contacts;
        this.mails = mails;
        this.settings = settings;
        this.mailbox = mailbox;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.activities = activities;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Override
    public List<StorefrontResponse> storefronts() {
        return mails.storefronts();
    }

    @Override
    public List<ShopProduct> products(UUID storefrontId, List<UUID> ids, String text) {
        return mails.products(storefrontId, ids, text);
    }

    @Override
    public List<CampaignResponse> list() {
        List<Campaign> found = campaigns.findAllByOrderByCreatedAtDesc(Limit.of(MAX_LIST));
        Map<UUID, MailOutcome> outcomes =
                mailbox.outcomes(found.stream().map(Campaign::getId).toList());
        return found.stream()
                .map(campaign -> toResponse(campaign, outcomes.getOrDefault(campaign.getId(), MailOutcome.NONE)))
                .toList();
    }

    @Override
    public CampaignResponse get(UUID id) {
        return toResponse(campaigns.findById(id).orElseThrow(() -> notFound(id)));
    }

    @Override
    @Transactional
    public CampaignResponse create(CampaignRequest request) {
        Campaign campaign = campaigns.save(new Campaign(
                request.storefrontId(),
                request.subject().trim(),
                request.body().strip(),
                Strings.trimToNull(request.language()),
                request.productIds()));
        record("NEWSLETTER_CREATED", campaign, "creata");
        return toResponse(campaign);
    }

    @Override
    @Transactional
    public CampaignResponse update(UUID id, CampaignRequest request) {
        Campaign campaign = lock(id);
        campaign.update(
                request.storefrontId(),
                request.subject().trim(),
                request.body().strip(),
                Strings.trimToNull(request.language()),
                request.productIds());
        return toResponse(campaign);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        Campaign campaign = lock(id);
        campaign.requireDeletable();
        campaigns.delete(campaign);
        record("NEWSLETTER_DELETED", campaign, "eliminata");
    }

    @Override
    public MailPreview preview(CampaignRequest request) {
        return mails.preview(request);
    }

    @Override
    @Transactional
    public void test(UUID id, String email) {
        mails.test(campaigns.findById(id).orElseThrow(() -> notFound(id)), email.trim());
    }

    @Override
    @Transactional
    public CampaignResponse schedule(UUID id, CampaignScheduleRequest request) {
        Campaign campaign = lock(id);
        if (!mails.canWrite(campaign.getStorefrontId())) {
            throw new BusinessRuleException(
                    MarketingErrorCode.NEWSLETTER_NOT_AVAILABLE,
                    "Collega prima un dominio all'insegna: i link delle email portano li'");
        }
        if (audience(campaign) == 0) {
            throw new BusinessRuleException(
                    MarketingErrorCode.INVALID_CAMPAIGN, "Non c'e' nessun iscritto a cui scrivere");
        }
        Instant now = clock.instant();
        Instant at = request.at();
        if (at != null && at.isBefore(now)) {
            throw new BusinessRuleException(MarketingErrorCode.INVALID_CAMPAIGN, "L'orario scelto e' gia' passato");
        }
        campaign.schedule(at == null ? now : at);
        record("NEWSLETTER_SCHEDULED", campaign, at == null ? "in partenza" : "programmata");
        return toResponse(campaign);
    }

    @Override
    @Transactional
    public CampaignResponse cancel(UUID id) {
        Campaign campaign = lock(id);
        campaign.cancel();
        record("NEWSLETTER_CANCELLED", campaign, "fermata");
        return toResponse(campaign);
    }

    /** Un blocco per newsletter a giro, ognuno nella sua transazione. */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int sendDue() {
        Instant now = clock.instant();
        int queued = 0;
        for (Object[] row : transactions.acrossTenants(() -> campaigns.due(now))) {
            UUID tenantId = (UUID) row[0];
            UUID id = (UUID) row[1];
            if (!tenantStatus.isActive(tenantId)) {
                continue;
            }
            try {
                queued += transactions.inTenant(tenantId, () -> sendBatch(id, now));
            } catch (RuntimeException e) {
                LOG.warn("Newsletter {} non inviata: si riprova al prossimo giro", id, e);
            }
        }
        return queued;
    }

    private int sendBatch(UUID id, Instant now) {
        Campaign campaign = lock(id);
        if (!campaign.isDue(now) || !settings.moduleActive()) {
            return 0;
        }
        Limit limit = Limit.of(batchSize);
        UUID after = campaign.getLastContactId();
        List<MarketingContact> batch = after == null
                ? contacts.firstSubscribers(campaign.getStorefrontId(), campaign.getLanguage(), limit)
                : contacts.nextSubscribers(campaign.getStorefrontId(), campaign.getLanguage(), after, limit);
        mails.campaign(campaign, batch);
        campaign.advance(batch.size(), batch.isEmpty() ? null : batch.getLast().getId(), batch.size() < batchSize, now);
        return batch.size();
    }

    private Campaign lock(UUID id) {
        return campaigns.lockById(id).orElseThrow(() -> notFound(id));
    }

    private static ResourceNotFoundException notFound(UUID id) {
        return new ResourceNotFoundException("Newsletter", id);
    }

    private void record(String action, Campaign campaign, String what) {
        activities.record(action, "Newsletter \"" + campaign.getSubject() + "\" " + what);
    }

    private long audience(Campaign campaign) {
        return contacts.countSubscribers(campaign.getStorefrontId(), campaign.getLanguage());
    }

    private CampaignResponse toResponse(Campaign campaign) {
        return toResponse(
                campaign, mailbox.outcomes(List.of(campaign.getId())).getOrDefault(campaign.getId(), MailOutcome.NONE));
    }

    private CampaignResponse toResponse(Campaign campaign, MailOutcome outcome) {
        return new CampaignResponse(
                campaign.getId(),
                campaign.getStorefrontId(),
                campaign.getSubject(),
                campaign.getBody(),
                campaign.getLanguage(),
                campaign.getProductIds(),
                campaign.getStatus(),
                campaign.getScheduledAt(),
                campaign.getStartedAt(),
                campaign.getSentAt(),
                audience(campaign),
                campaign.getRecipients(),
                outcome.sent(),
                outcome.failed(),
                Objects.requireNonNullElseGet(campaign.getCreatedAt(), clock::instant));
    }
}
