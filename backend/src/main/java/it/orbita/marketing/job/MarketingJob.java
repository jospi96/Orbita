package it.orbita.marketing.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import it.orbita.marketing.service.CampaignService;
import it.orbita.marketing.service.CartReminderService;

/** Manda le newsletter in partenza e i promemoria dei carrelli abbandonati. */
@Component
class MarketingJob {

    private static final Logger LOG = LoggerFactory.getLogger(MarketingJob.class);

    private final CampaignService campaigns;
    private final CartReminderService reminders;

    MarketingJob(CampaignService campaigns, CartReminderService reminders) {
        this.campaigns = campaigns;
        this.reminders = reminders;
    }

    @Scheduled(fixedDelayString = "${orbita.marketing.campaign-delay:PT1M}")
    void sendCampaigns() {
        int queued = campaigns.sendDue();
        if (queued > 0) {
            LOG.info("Email di newsletter messe in coda: {}", queued);
        }
    }

    @Scheduled(fixedDelayString = "${orbita.marketing.cart-delay:PT10M}")
    void remindCarts() {
        int sent = reminders.sendDue();
        if (sent > 0) {
            LOG.info("Promemoria di carrelli abbandonati messi in coda: {}", sent);
        }
    }
}
