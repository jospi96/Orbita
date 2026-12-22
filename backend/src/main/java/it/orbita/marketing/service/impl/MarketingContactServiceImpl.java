package it.orbita.marketing.service.impl;

import java.time.Clock;
import java.util.Locale;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.marketing.dao.CartReminderRepository;
import it.orbita.marketing.dao.MarketingContactRepository;
import it.orbita.marketing.dto.ContactPageResponse;
import it.orbita.marketing.dto.ContactRequest;
import it.orbita.marketing.dto.ContactResponse;
import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.model.ContactSource;
import it.orbita.marketing.model.NewsletterStatus;
import it.orbita.marketing.service.MarketingContactService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Csv;

@Service
@Transactional(readOnly = true)
class MarketingContactServiceImpl implements MarketingContactService {

    private static final int MAX_PAGE = 100;

    private final MarketingContactRepository contacts;
    private final CartReminderRepository reminders;
    private final ContactRegistryServiceImpl registry;
    private final StorefrontAdminService storefronts;
    private final ActivityLog activities;
    private final Clock clock;

    MarketingContactServiceImpl(
            MarketingContactRepository contacts,
            CartReminderRepository reminders,
            ContactRegistryServiceImpl registry,
            StorefrontAdminService storefronts,
            ActivityLog activities,
            Clock clock) {
        this.contacts = contacts;
        this.reminders = reminders;
        this.registry = registry;
        this.storefronts = storefronts;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public ContactPageResponse search(@Nullable NewsletterStatus newsletter, @Nullable String q, int page, int size) {
        String text = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE));
        Page<MarketingContact> found = contacts.search(newsletter, text, pageable);
        return new ContactPageResponse(
                found.getContent().stream()
                        .map(MarketingContactServiceImpl::toResponse)
                        .toList(),
                found.getTotalElements(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                contacts.countByNewsletter(NewsletterStatus.SUBSCRIBED));
    }

    @Override
    @Transactional
    public ContactResponse add(ContactRequest request) {
        StorefrontResponse storefront = storefronts.get(request.storefrontId());
        String language = request.language() != null && storefront.languages().contains(request.language())
                ? request.language()
                : storefront.defaultLanguage();
        MarketingContact contact = registry.requestSubscription(
                storefront.id(), request.email(), request.firstName(), language, ContactSource.MANUAL);
        activities.record("NEWSLETTER_CONTACT_ADDED", "Invitato alla newsletter " + contact.getEmail());
        return toResponse(contact);
    }

    @Override
    @Transactional
    public ContactResponse unsubscribe(UUID id) {
        MarketingContact contact = find(id);
        contact.unsubscribe(clock.instant());
        activities.record("NEWSLETTER_CONTACT_REMOVED", "Tolto dalla newsletter " + contact.getEmail());
        return toResponse(contact);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        MarketingContact contact = find(id);
        reminders.deleteByEmail(contact.getEmail());
        contacts.delete(contact);
        activities.record("NEWSLETTER_CONTACT_DELETED", "Contatto del marketing eliminato");
    }

    @Override
    public String export() {
        StringBuilder csv = new StringBuilder(Csv.BOM);
        Csv.row(csv, "Email", "Nome", "Lingua", "Iscritto il", "Origine");
        Page<MarketingContact> page;
        Pageable next = PageRequest.of(0, 500);
        do {
            page = contacts.search(NewsletterStatus.SUBSCRIBED, null, next);
            page.forEach(contact -> Csv.row(
                    csv,
                    contact.getEmail(),
                    contact.getFirstName(),
                    contact.getLanguage(),
                    String.valueOf(contact.getConfirmedAt()),
                    contact.getSource().name()));
            next = next.next();
        } while (page.hasNext());
        return csv.toString();
    }

    private MarketingContact find(UUID id) {
        return contacts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Contatto", id));
    }

    private static ContactResponse toResponse(MarketingContact contact) {
        return new ContactResponse(
                contact.getId(),
                contact.getStorefrontId(),
                contact.getEmail(),
                contact.getFirstName(),
                contact.getLanguage(),
                contact.getNewsletter(),
                contact.getSource(),
                contact.getRequestedAt(),
                contact.getConfirmedAt(),
                contact.getUnsubscribedAt(),
                contact.isCartRemindersStopped(),
                contact.getCreatedAt());
    }
}
