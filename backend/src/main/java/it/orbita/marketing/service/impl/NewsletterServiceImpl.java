package it.orbita.marketing.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.ShopStorefrontResponse;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.marketing.dao.MarketingContactRepository;
import it.orbita.marketing.dto.ContactPreferences;
import it.orbita.marketing.dto.ContactPreferencesRequest;
import it.orbita.marketing.dto.NewsletterInfo;
import it.orbita.marketing.dto.NewsletterSubscribeRequest;
import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.entity.MarketingSettings;
import it.orbita.marketing.exception.MarketingErrorCode;
import it.orbita.marketing.model.ContactSource;
import it.orbita.marketing.model.NewsletterStatus;
import it.orbita.marketing.service.NewsletterService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.AttemptLimiter;

@Service
@Transactional(readOnly = true)
class NewsletterServiceImpl implements NewsletterService {

    private static final int MAX_PER_IP = 10;
    private static final int MAX_PER_EMAIL = 3;

    private final MarketingContactRepository contacts;
    private final ContactRegistryServiceImpl registry;
    private final MarketingSettingsServiceImpl settings;
    private final MarketingMailServiceImpl mails;
    private final ShopService shop;
    private final AttemptLimiter attempts;
    private final Clock clock;

    NewsletterServiceImpl(
            MarketingContactRepository contacts,
            ContactRegistryServiceImpl registry,
            MarketingSettingsServiceImpl settings,
            MarketingMailServiceImpl mails,
            ShopService shop,
            Clock clock) {
        this.contacts = contacts;
        this.registry = registry;
        this.settings = settings;
        this.mails = mails;
        this.shop = shop;
        this.attempts = new AttemptLimiter(Duration.ofHours(1), clock);
        this.clock = clock;
    }

    @Override
    public NewsletterInfo info(String domain) {
        return info(shop.storefront(domain, null, null).storefrontId());
    }

    private NewsletterInfo info(UUID storefrontId) {
        boolean available = settings.moduleActive() && mails.canWrite(storefrontId);
        MarketingSettings current = settings.current();
        return new NewsletterInfo(
                available && current.isNewsletterEnabled(), available && current.isCartRecoveryEnabled());
    }

    @Override
    @Transactional
    public void subscribe(String domain, NewsletterSubscribeRequest request, String clientIp) {
        ShopStorefrontResponse storefront = shop.storefront(domain, request.language(), null);
        if (!info(storefront.storefrontId()).newsletter()) {
            throw new BusinessRuleException(MarketingErrorCode.NEWSLETTER_NOT_AVAILABLE, "La newsletter non e' attiva");
        }
        limit("ip:" + clientIp, MAX_PER_IP);
        limit("email:" + request.email().trim().toLowerCase(Locale.ROOT), MAX_PER_EMAIL);
        registry.requestSubscription(
                storefront.storefrontId(),
                request.email(),
                request.firstName(),
                storefront.language(),
                request.fromCheckout() ? ContactSource.CHECKOUT : ContactSource.FOOTER);
    }

    /** Evita che il modulo serva a riempire di conferme la casella di qualcun altro. */
    private void limit(String key, int max) {
        if (attempts.waitFor(key, max).isPositive()) {
            throw new BusinessRuleException(
                    MarketingErrorCode.TOO_MANY_REQUESTS, "Troppe richieste: riprova piu' tardi");
        }
        attempts.record(key);
    }

    @Override
    @Transactional
    public ContactPreferences confirm(String token) {
        MarketingContact contact = find(token);
        if (contact.getNewsletter() == NewsletterStatus.PENDING) {
            contact.subscribe(clock.instant());
        }
        return toPreferences(contact);
    }

    @Override
    public ContactPreferences preferences(String token) {
        return toPreferences(find(token));
    }

    @Override
    @Transactional
    public ContactPreferences updatePreferences(String token, ContactPreferencesRequest request) {
        MarketingContact contact = find(token);
        if (request.newsletter()) {
            contact.subscribe(clock.instant());
        } else {
            contact.unsubscribe(clock.instant());
        }
        contact.stopCartReminders(!request.cartReminders());
        return toPreferences(contact);
    }

    @Override
    @Transactional
    public void unsubscribe(String token) {
        MarketingContact contact = find(token);
        contact.unsubscribe(clock.instant());
        contact.stopCartReminders(true);
    }

    private MarketingContact find(String token) {
        return contacts.findByToken(token).orElseThrow(() -> new ResourceNotFoundException("Contatto", "***"));
    }

    private static ContactPreferences toPreferences(MarketingContact contact) {
        return new ContactPreferences(
                masked(contact.getEmail()), contact.getNewsletter(), !contact.isCartRemindersStopped());
    }

    /** "an***@example.com": un link inoltrato non svela l'indirizzo. */
    private static String masked(String email) {
        int at = email.indexOf('@');
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }
}
