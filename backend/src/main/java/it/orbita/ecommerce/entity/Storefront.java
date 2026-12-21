package it.orbita.ecommerce.entity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Insegna: un negozio online dell'azienda, con le sue lingue e valute e i dati mostrati nel footer.
 * Un'azienda puo' averne piu' d'una, ognuna raggiunta dai propri domini.
 */
@Entity
@Table(name = "shop_storefront")
public class Storefront extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "base_path", nullable = false, length = 50)
    private String basePath = "shop";

    @Column(name = "default_language", nullable = false, length = 2)
    private String defaultLanguage;

    @Column(name = "default_currency", nullable = false, length = 3)
    private String defaultCurrency;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_storefront_language", joinColumns = @JoinColumn(name = "storefront_id"))
    @OrderColumn(name = "position")
    @Column(name = "language", nullable = false, length = 2)
    private List<String> languages = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_storefront_currency", joinColumns = @JoinColumn(name = "storefront_id"))
    @OrderColumn(name = "position")
    @Column(name = "currency", nullable = false, length = 3)
    private List<String> currencies = new ArrayList<>();

    @Column(name = "company_name", length = 200)
    private @Nullable String companyName;

    @Column(name = "vat_id", length = 30)
    private @Nullable String vatId;

    @Column(length = 300)
    private @Nullable String address;

    @Column(length = 200)
    private @Nullable String email;

    @Column(length = 50)
    private @Nullable String phone;

    @Column(name = "footer_text", length = 1000)
    private @Nullable String footerText;

    /** Immagine della home, al posto del nome dell'insegna; nulla se si mostra il nome. */
    @Column(name = "hero_media_id")
    private @Nullable UUID heroMediaId;

    protected Storefront() {}

    public Storefront(
            String name,
            String defaultLanguage,
            Set<String> languages,
            String defaultCurrency,
            Set<String> currencies) {
        this.name = Strings.requireText(name, "Nome dell'insegna");
        setLocale(defaultLanguage, languages, defaultCurrency, currencies);
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public String getBasePath() {
        return basePath;
    }

    public String getDefaultLanguage() {
        return defaultLanguage;
    }

    public String getDefaultCurrency() {
        return defaultCurrency;
    }

    public List<String> getLanguages() {
        return List.copyOf(languages);
    }

    public List<String> getCurrencies() {
        return List.copyOf(currencies);
    }

    public @Nullable String getCompanyName() {
        return companyName;
    }

    public @Nullable String getVatId() {
        return vatId;
    }

    public @Nullable String getAddress() {
        return address;
    }

    public @Nullable String getEmail() {
        return email;
    }

    public @Nullable String getPhone() {
        return phone;
    }

    public @Nullable String getFooterText() {
        return footerText;
    }

    public @Nullable UUID getHeroMediaId() {
        return heroMediaId;
    }

    public void changeHeroImage(@Nullable UUID mediaId) {
        this.heroMediaId = mediaId;
    }

    public void rename(String name, boolean active, String basePath) {
        this.name = Strings.requireText(name, "Nome dell'insegna");
        this.active = active;
        String path = Strings.requireText(basePath, "Percorso del negozio").replaceAll("^/+|/+$", "");
        if (!path.matches("[a-z0-9][a-z0-9-]{0,48}")) {
            throw new DomainValidationException(
                    "Il percorso del negozio usa solo lettere minuscole, numeri e trattini");
        }
        this.basePath = path;
    }

    /** La lingua e la valuta predefinite fanno sempre parte di quelle attive e vengono per prime. */
    public final void setLocale(
            String defaultLanguage, Set<String> languages, String defaultCurrency, Set<String> currencies) {
        this.defaultLanguage = defaultLanguage;
        this.defaultCurrency = defaultCurrency;
        this.languages.clear();
        this.languages.addAll(firstThenSorted(defaultLanguage, languages));
        this.currencies.clear();
        this.currencies.addAll(firstThenSorted(defaultCurrency, currencies));
    }

    public void updateFooter(
            @Nullable String companyName,
            @Nullable String vatId,
            @Nullable String address,
            @Nullable String email,
            @Nullable String phone,
            @Nullable String footerText) {
        this.companyName = Strings.trimToNull(companyName);
        this.vatId = Strings.trimToNull(vatId);
        this.address = Strings.trimToNull(address);
        this.email = Strings.trimToNull(email);
        this.phone = Strings.trimToNull(phone);
        this.footerText = Strings.trimToNull(footerText);
    }

    private static Set<String> firstThenSorted(String first, Set<String> others) {
        Set<String> ordered = new LinkedHashSet<>();
        ordered.add(first);
        others.stream().sorted().forEach(ordered::add);
        return ordered;
    }
}
