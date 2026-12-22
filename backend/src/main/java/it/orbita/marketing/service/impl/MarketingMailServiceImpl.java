package it.orbita.marketing.service.impl;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriUtils;

import it.orbita.appearance.service.AppearanceService;
import it.orbita.ecommerce.dto.AbandonedCart;
import it.orbita.ecommerce.dto.ShopCartLine;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.ecommerce.service.ShopLinkService;
import it.orbita.ecommerce.service.ShopService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.marketing.dto.CampaignRequest;
import it.orbita.marketing.dto.MailPreview;
import it.orbita.marketing.entity.Campaign;
import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.exception.MarketingErrorCode;
import it.orbita.marketing.util.MailBody;
import it.orbita.notification.dto.HtmlMail;
import it.orbita.notification.service.HtmlMailService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;

/** Scrive le email del marketing con il colore e i dati dell'azienda e le passa alle notifiche. */
@Service
class MarketingMailServiceImpl {

    private static final String BUNDLE = "marketing-messages";
    private static final String NAME_PLACEHOLDER = "{nome}";
    private static final int MAX_FOUND = 8;
    /** Link dell'anteprima: non porta a nessun contatto. */
    private static final String PREVIEW_TOKEN = "anteprima";

    private final HtmlMailService mails;
    private final StorefrontAdminService storefronts;
    private final ShopService shop;
    private final ShopLinkService links;
    private final AppearanceService appearance;

    MarketingMailServiceImpl(
            HtmlMailService mails,
            StorefrontAdminService storefronts,
            ShopService shop,
            ShopLinkService links,
            AppearanceService appearance) {
        this.mails = mails;
        this.storefronts = storefronts;
        this.shop = shop;
        this.links = links;
        this.appearance = appearance;
    }

    /** Insegna con quello che serve a scrivere le sue email. */
    private record Sender(StorefrontResponse storefront, String root, String color) {

        MailBody body(String language) {
            return new MailBody(new MailBody.Brand(storefront.name(), color, language));
        }

        String page(String path) {
            return root + "/shop" + path;
        }
    }

    List<StorefrontResponse> storefronts() {
        return storefronts.list();
    }

    List<ShopProduct> products(UUID storefrontId, List<UUID> ids, String text) {
        return ids.isEmpty() ? shop.find(storefrontId, text, MAX_FOUND) : shop.selection(storefrontId, ids, null);
    }

    boolean canWrite(UUID storefrontId) {
        return links.root(storefrontId).isPresent();
    }

    void confirmation(MarketingContact contact) {
        Sender sender = sender(contact.getStorefrontId());
        ResourceBundle texts = texts(contact.getLanguage());
        String shopName = sender.storefront().name();
        MailBody body = sender.body(contact.getLanguage())
                .paragraphs(greeting(texts, contact.getFirstName()))
                .paragraphs(texts.getString("newsletter.confirm.body").formatted(shopName))
                .button(
                        texts.getString("newsletter.confirm.button"),
                        sender.page("/newsletter/confirm/" + contact.getToken()))
                .paragraphs(texts.getString("newsletter.confirm.ignore"));
        String footer = company(sender.storefront());
        queue(
                contact.getId(),
                contact,
                texts.getString("newsletter.confirm.subject").formatted(shopName),
                body.text(footer),
                body.html(footer),
                null);
    }

    void campaign(Campaign campaign, List<MarketingContact> contacts) {
        Sender sender = sender(campaign.getStorefrontId());
        Map<String, List<ShopProduct>> products = new HashMap<>();
        for (MarketingContact contact : contacts) {
            String language = contact.getLanguage();
            List<ShopProduct> selected = products.computeIfAbsent(
                    language, key -> shop.selection(campaign.getStorefrontId(), campaign.getProductIds(), key));
            MailBody body =
                    newsletter(sender, language, personal(campaign.getBody(), contact.getFirstName()), selected);
            String footer = footer(sender, language, contact.getToken(), "newsletter.footer");
            queue(
                    campaign.getId(),
                    contact,
                    personal(campaign.getSubject(), contact.getFirstName()),
                    body.text(footer),
                    body.html(footer),
                    unsubscribeUrl(sender, contact));
        }
    }

    MailPreview preview(CampaignRequest request) {
        Rendered mail = render(
                request.storefrontId(), request.subject(), request.body(), request.language(), request.productIds());
        return new MailPreview(mail.subject(), mail.html());
    }

    /** Prova: la referenza e' casuale, cosi' non entra nei conti della newsletter. */
    void test(Campaign campaign, String email) {
        Rendered mail = render(
                campaign.getStorefrontId(),
                campaign.getSubject(),
                campaign.getBody(),
                campaign.getLanguage(),
                campaign.getProductIds());
        mails.queue(new HtmlMail(
                TenantContext.require(),
                UUID.randomUUID(),
                null,
                email,
                "[Prova] " + mail.subject(),
                mail.text(),
                mail.html(),
                null));
    }

    private record Rendered(String subject, String text, String html) {}

    private Rendered render(
            UUID storefrontId, String subject, String content, @Nullable String language, List<UUID> productIds) {
        Sender sender = sender(storefrontId);
        String lang = language == null ? sender.storefront().defaultLanguage() : language;
        MailBody body =
                newsletter(sender, lang, personal(content, "Anna"), shop.selection(storefrontId, productIds, lang));
        String footer = footer(sender, lang, PREVIEW_TOKEN, "newsletter.footer");
        return new Rendered(personal(subject, "Anna"), body.text(footer), body.html(footer));
    }

    private MailBody newsletter(Sender sender, String language, String content, List<ShopProduct> products) {
        MailBody body = sender.body(language).paragraphs(content);
        ResourceBundle texts = texts(language);
        for (ShopProduct product : products) {
            String price = amount(language, product.priceFrom());
            boolean from = product.variants().stream()
                            .map(variant -> variant.price().amount())
                            .distinct()
                            .count()
                    > 1;
            body.item(
                    image(
                            sender,
                            product.images().isEmpty()
                                    ? null
                                    : product.images().getFirst().url()),
                    product.title(),
                    from ? texts.getString("price.from").formatted(price) : price,
                    sender.page("/p/" + product.code() + "/" + product.slug()));
        }
        body.space();
        return body.button(texts.getString("newsletter.button"), sender.page(""));
    }

    /** @param code codice sconto offerto con il promemoria, se c'e' */
    void cartReminder(AbandonedCart cart, MarketingContact contact, UUID reference, int step, @Nullable String code) {
        Sender sender = sender(cart.storefrontId());
        String language = cart.language();
        ResourceBundle texts = texts(language);
        String key = step == 1 ? "cart.first" : "cart.second";
        MailBody body = sender.body(language)
                .paragraphs(greeting(texts, contact.getFirstName()))
                .paragraphs(texts.getString(key + ".body")
                        .formatted(sender.storefront().name()));
        if (code != null) {
            body.paragraphs(texts.getString("cart.code").formatted(code));
        }
        for (ShopCartLine line : cart.lines()) {
            body.item(
                    image(sender, line.imageUrl()),
                    line.title(),
                    line.quantity() + " x " + amount(language, line.unitPrice()),
                    null);
        }
        String link = "/cart/recover/" + cart.token()
                + (code == null ? "" : "?code=" + UriUtils.encodeQueryParam(code, StandardCharsets.UTF_8));
        body.space()
                .paragraphs(texts.getString("cart.total").formatted(amount(language, cart.subtotal())))
                .button(texts.getString("cart.button"), sender.page(link));
        String footer = footer(sender, language, contact.getToken(), "cart.footer");
        queue(
                reference,
                contact,
                texts.getString(key + ".subject").formatted(sender.storefront().name()),
                body.text(footer),
                body.html(footer),
                unsubscribeUrl(sender, contact));
    }

    // --- pezzi comuni --------------------------------------------------------------------------

    private Sender sender(UUID storefrontId) {
        String root = links.root(storefrontId)
                .orElseThrow(() -> new BusinessRuleException(
                        MarketingErrorCode.NEWSLETTER_NOT_AVAILABLE,
                        "Collega prima un dominio all'insegna: i link delle email portano li'"));
        return new Sender(
                storefronts.get(storefrontId),
                root,
                appearance.effective(TenantContext.require()).primaryColor());
    }

    private void queue(
            UUID reference,
            MarketingContact contact,
            String subject,
            String text,
            String html,
            @Nullable String unsubscribeUrl) {
        mails.queue(new HtmlMail(
                TenantContext.require(),
                reference,
                contact.getFirstName(),
                contact.getEmail(),
                subject,
                text,
                html,
                unsubscribeUrl));
    }

    private static String unsubscribeUrl(Sender sender, MarketingContact contact) {
        return sender.root() + "/api/v1/shop/newsletter/contacts/" + contact.getToken() + "/unsubscribe";
    }

    private static String footer(Sender sender, String language, String token, String key) {
        StorefrontResponse storefront = sender.storefront();
        return texts(language).getString(key).formatted(storefront.name(), sender.page("/preferences/" + token)) + "\n"
                + company(storefront);
    }

    /** Chi scrive deve sempre farsi riconoscere. */
    private static String company(StorefrontResponse storefront) {
        String vat = storefront.vatId() == null ? null : "P. IVA " + storefront.vatId();
        String name = storefront.companyName() == null ? storefront.name() : storefront.companyName();
        return Stream.of(name, storefront.address(), vat)
                .filter(Objects::nonNull)
                .filter(part -> !part.isBlank())
                .collect(Collectors.joining(" - "));
    }

    private static @Nullable String image(Sender sender, @Nullable String url) {
        return url == null || !url.startsWith("/") ? url : sender.root() + url;
    }

    private static String greeting(ResourceBundle texts, @Nullable String name) {
        return name == null
                ? texts.getString("greeting.anonymous")
                : texts.getString("greeting").formatted(name);
    }

    /** "Ciao {nome}," diventa "Ciao Anna,", o "Ciao," per chi non ha lasciato il nome. */
    private static String personal(String content, @Nullable String name) {
        return name == null
                ? content.replace(" " + NAME_PLACEHOLDER, "").replace(NAME_PLACEHOLDER, "")
                : content.replace(NAME_PLACEHOLDER, name);
    }

    private static String amount(String language, ShopPrice price) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.of(language));
        format.setMinimumFractionDigits(2);
        return format.format(price.amount()) + " " + price.currency();
    }

    private static ResourceBundle texts(String language) {
        return ResourceBundle.getBundle(
                BUNDLE,
                Locale.of(language),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }
}
