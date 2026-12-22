package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import it.orbita.customer.model.ContactChannel;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dao.StorefrontDomainRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.ShopAccount;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.event.ShopMessageRequested;
import it.orbita.shared.tenancy.TenantContext;

/**
 * Scrive gli avvisi per i clienti nella lingua dell'ordine (italiano, altrimenti inglese) e li passa
 * alle notifiche. I testi stanno in {@code shop-messages*.properties}.
 */
@Service
class ShopMessageServiceImpl {

    private static final String BUNDLE = "shop-messages";
    private static final int MAX_BODY = 4000;

    private final StorefrontRepository storefronts;
    private final StorefrontDomainRepository domains;
    private final ShopSettingsRepository settings;
    private final ApplicationEventPublisher events;
    private final String baseUrl;

    ShopMessageServiceImpl(
            StorefrontRepository storefronts,
            StorefrontDomainRepository domains,
            ShopSettingsRepository settings,
            ApplicationEventPublisher events,
            @Value("${orbita.shop.base-url:}") String baseUrl) {
        this.storefronts = storefronts;
        this.domains = domains;
        this.settings = settings;
        this.events = events;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    /**
     * Avviso su un ordine, sui canali scelti dall'azienda.
     *
     * @param key messaggio, es. {@code order.shipped}
     * @param details righe in piu' (tracking, IBAN, nota dell'azienda); quelle vuote si saltano
     */
    void order(ShopOrder order, String key, String... details) {
        ShopSettings current = settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
        Set<ContactChannel> channels = EnumSet.noneOf(ContactChannel.class);
        if (current.isNotifyEmail()) {
            channels.add(ContactChannel.EMAIL);
        }
        if (current.isNotifySms()) {
            channels.add(ContactChannel.SMS);
        }
        if (current.isNotifyWhatsapp()) {
            channels.add(ContactChannel.WHATSAPP);
        }
        if (channels.isEmpty()) {
            return;
        }
        ResourceBundle texts = texts(order.getLanguage());
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add(texts.getString(key + ".body").formatted(order.getNumber()));
        paragraphs.addAll(
                Arrays.stream(details).filter(detail -> !detail.isBlank()).toList());
        link(order.getStorefrontId(), "/order/" + order.getToken())
                .ifPresent(url -> paragraphs.add(texts.getString("order.link").formatted(url)));
        OrderCustomer customer = order.getCustomer();
        publish(
                order.getId(),
                new Recipient(customer.getFirstName(), customer.getEmail(), customer.getPhone()),
                channels,
                texts,
                texts.getString(key + ".subject").formatted(order.getNumber()),
                paragraphs,
                order.getStorefrontId());
    }

    /**
     * Link una tantum per un account, solo via email. Il link porta sempre sul dominio registrato
     * dall'azienda, mai su quello scritto nella richiesta: altrimenti si potrebbe rubare il segreto.
     *
     * @return falso se l'azienda non ha un dominio a cui mandare il cliente
     */
    boolean account(ShopAccount account, Storefront storefront, String key, String path) {
        Optional<String> url = link(storefront.getId(), path);
        if (url.isEmpty()) {
            return false;
        }
        ResourceBundle texts = texts(storefront.getDefaultLanguage());
        publish(
                account.getId(),
                new Recipient(account.getFirstName(), account.getEmail(), null),
                Set.of(ContactChannel.EMAIL),
                texts,
                texts.getString(key + ".subject").formatted(storefront.getName()),
                List.of(texts.getString(key + ".body").formatted(storefront.getName(), url.get())),
                storefront.getId());
        return true;
    }

    /** Testo con parametri nella lingua dell'ordine, per comporre i dettagli di un avviso. */
    static String text(ShopOrder order, String key, Object... args) {
        return texts(order.getLanguage()).getString(key).formatted(args);
    }

    /** "12,90 EUR": importo leggibile nella lingua dell'ordine. */
    static String amount(ShopOrder order, BigDecimal amount) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.of(order.getLanguage()));
        format.setMinimumFractionDigits(2);
        return format.format(amount) + " " + order.getCurrency();
    }

    private record Recipient(
            String name, String email, @Nullable String phone) {}

    private void publish(
            UUID referenceId,
            Recipient recipient,
            Set<ContactChannel> channels,
            ResourceBundle texts,
            String subject,
            List<String> paragraphs,
            UUID storefrontId) {
        String signature =
                storefronts.findById(storefrontId).map(Storefront::getName).orElse("");
        String body = texts.getString("greeting").formatted(recipient.name()) + "\n\n" + String.join("\n\n", paragraphs)
                + "\n\n" + signature;
        // Il tenant viene dal contesto: un ordine appena salvato non lo ha ancora sull'entita'.
        events.publishEvent(new ShopMessageRequested(
                TenantContext.require(),
                referenceId,
                recipient.name(),
                recipient.email(),
                recipient.phone(),
                channels,
                subject,
                body.length() > MAX_BODY ? body.substring(0, MAX_BODY) : body));
    }

    private Optional<String> link(UUID storefrontId, String path) {
        return domains.findByStorefrontIdOrderByDomainAsc(storefrontId).stream()
                .findFirst()
                .map(domain -> "https://" + domain.getDomain())
                .or(() -> baseUrl.isBlank() ? Optional.empty() : Optional.of(baseUrl))
                .map(root -> root + "/shop" + path);
    }

    private static ResourceBundle texts(String language) {
        return ResourceBundle.getBundle(
                BUNDLE,
                Locale.of(language),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }
}
