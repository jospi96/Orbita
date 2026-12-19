package it.orbita.appearance.entity;

import java.util.Locale;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import it.orbita.appearance.model.UiTemplate;
import it.orbita.shared.entity.BaseEntity;

/**
 * Tema completo della piattaforma ({@code tenantId} nullo, una sola riga) o di un salone. Un salone
 * senza riga propria usa quello della piattaforma. Non e' tenant-scoped: lo gestisce il super admin
 * e la pagina pubblica deve poterlo leggere.
 */
@Entity
@Table(name = "theme_settings")
public class ThemeSettings extends BaseEntity {

    @Column(name = "tenant_id", unique = true, updatable = false)
    private UUID tenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private UiTemplate template;

    @Column(name = "primary_color", nullable = false, length = 7)
    private String primaryColor;

    @Column(name = "secondary_color", nullable = false, length = 7)
    private String secondaryColor;

    @Column(name = "background_color", nullable = false, length = 7)
    private String backgroundColor;

    @Column(name = "surface_color", nullable = false, length = 7)
    private String surfaceColor;

    @Column(name = "text_color", nullable = false, length = 7)
    private String textColor;

    @Column(name = "font_family", nullable = false, length = 100)
    private String fontFamily;

    @Column(name = "radius_px", nullable = false)
    private int radiusPx;

    @Column(name = "logo_id")
    private UUID logoId;

    @Column(name = "favicon_id")
    private UUID faviconId;

    @Column(name = "cover_id")
    private UUID coverId;

    protected ThemeSettings() {}

    /** Tema di un salone che parte da una copia di quello della piattaforma. */
    public static ThemeSettings copyFor(UUID tenantId, ThemeSettings base) {
        ThemeSettings theme = new ThemeSettings();
        theme.tenantId = tenantId;
        theme.apply(new ThemeValues(
                base.template,
                base.primaryColor,
                base.secondaryColor,
                base.backgroundColor,
                base.surfaceColor,
                base.textColor,
                base.fontFamily,
                base.radiusPx,
                base.logoId,
                base.faviconId,
                base.coverId));
        return theme;
    }

    public void apply(ThemeValues values) {
        template = values.template();
        primaryColor = values.primaryColor().toUpperCase(Locale.ROOT);
        secondaryColor = values.secondaryColor().toUpperCase(Locale.ROOT);
        backgroundColor = values.backgroundColor().toUpperCase(Locale.ROOT);
        surfaceColor = values.surfaceColor().toUpperCase(Locale.ROOT);
        textColor = values.textColor().toUpperCase(Locale.ROOT);
        fontFamily = values.fontFamily().strip();
        radiusPx = values.radiusPx();
        logoId = values.logoId();
        faviconId = values.faviconId();
        coverId = values.coverId();
    }

    public void changeTemplate(UiTemplate newTemplate) {
        template = newTemplate;
    }

    /** Valori modificabili del tema, gia' validati. */
    public record ThemeValues(
            UiTemplate template,
            String primaryColor,
            String secondaryColor,
            String backgroundColor,
            String surfaceColor,
            String textColor,
            String fontFamily,
            int radiusPx,
            UUID logoId,
            UUID faviconId,
            UUID coverId) {}

    public UUID getTenantId() {
        return tenantId;
    }

    public UiTemplate getTemplate() {
        return template;
    }

    public String getPrimaryColor() {
        return primaryColor;
    }

    public String getSecondaryColor() {
        return secondaryColor;
    }

    public String getBackgroundColor() {
        return backgroundColor;
    }

    public String getSurfaceColor() {
        return surfaceColor;
    }

    public String getTextColor() {
        return textColor;
    }

    public String getFontFamily() {
        return fontFamily;
    }

    public int getRadiusPx() {
        return radiusPx;
    }

    public UUID getLogoId() {
        return logoId;
    }

    public UUID getFaviconId() {
        return faviconId;
    }

    public UUID getCoverId() {
        return coverId;
    }
}
