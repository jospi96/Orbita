package it.orbita.marketing.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.marketing.dto.CampaignRequest;
import it.orbita.marketing.dto.CampaignResponse;
import it.orbita.marketing.dto.CampaignScheduleRequest;
import it.orbita.marketing.dto.CampaignTestRequest;
import it.orbita.marketing.dto.CartReminderPageResponse;
import it.orbita.marketing.dto.ContactPageResponse;
import it.orbita.marketing.dto.ContactRequest;
import it.orbita.marketing.dto.ContactResponse;
import it.orbita.marketing.dto.MailPreview;
import it.orbita.marketing.dto.MarketingSettingsDto;
import it.orbita.marketing.model.NewsletterStatus;
import it.orbita.marketing.service.CampaignService;
import it.orbita.marketing.service.CartReminderService;
import it.orbita.marketing.service.MarketingContactService;
import it.orbita.marketing.service.MarketingSettingsService;
import it.orbita.shared.web.ApiPaths;

/** Newsletter, iscritti e carrelli abbandonati nel gestionale. */
@RestController
@RequestMapping(ApiPaths.MARKETING)
@Tag(name = "Marketing")
@PreAuthorize("hasAuthority('MARKETING_MANAGE')")
class MarketingController {

    private final MarketingSettingsService settings;
    private final MarketingContactService contacts;
    private final CampaignService campaigns;
    private final CartReminderService reminders;

    MarketingController(
            MarketingSettingsService settings,
            MarketingContactService contacts,
            CampaignService campaigns,
            CartReminderService reminders) {
        this.settings = settings;
        this.contacts = contacts;
        this.campaigns = campaigns;
        this.reminders = reminders;
    }

    @GetMapping("/settings")
    @Operation(summary = "Impostazioni di newsletter e promemoria")
    MarketingSettingsDto settings() {
        return settings.get();
    }

    @PutMapping("/settings")
    @Operation(summary = "Attiva newsletter e promemoria e sceglie quando mandarli")
    MarketingSettingsDto updateSettings(@Valid @RequestBody MarketingSettingsDto request) {
        return settings.update(request);
    }

    @GetMapping("/contacts")
    @Operation(summary = "Contatti filtrabili per stato dell'iscrizione, email o nome")
    ContactPageResponse contacts(
            @RequestParam(required = false) @Nullable NewsletterStatus newsletter,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return contacts.search(newsletter, q, page, size);
    }

    @PostMapping("/contacts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Invita una persona a iscriversi: riceve l'email di conferma")
    ContactResponse addContact(@Valid @RequestBody ContactRequest request) {
        return contacts.add(request);
    }

    @PostMapping("/contacts/{id}/unsubscribe")
    @Operation(summary = "Toglie una persona dalla newsletter")
    ContactResponse unsubscribeContact(@PathVariable UUID id) {
        return contacts.unsubscribe(id);
    }

    @DeleteMapping("/contacts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina un contatto e i suoi promemoria")
    void deleteContact(@PathVariable UUID id) {
        contacts.delete(id);
    }

    @GetMapping(value = "/contacts/export", produces = "text/csv")
    @Operation(summary = "Iscritti confermati in CSV")
    ResponseEntity<byte[]> exportContacts() {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("iscritti-newsletter.csv")
                                .build()
                                .toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(contacts.export().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/storefronts")
    @Operation(summary = "Insegne che possono mandare newsletter")
    List<StorefrontResponse> storefronts() {
        return campaigns.storefronts();
    }

    @GetMapping("/products")
    @Operation(summary = "Prodotti in vendita da mettere in una newsletter, per testo o per id")
    List<ShopProduct> products(
            @RequestParam UUID storefrontId,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") List<UUID> ids) {
        return campaigns.products(storefrontId, ids, q);
    }

    @GetMapping("/campaigns")
    @Operation(summary = "Newsletter dalla piu' recente, con l'esito degli invii")
    List<CampaignResponse> campaigns() {
        return campaigns.list();
    }

    @GetMapping("/campaigns/{id}")
    @Operation(summary = "Una newsletter")
    CampaignResponse campaign(@PathVariable UUID id) {
        return campaigns.get(id);
    }

    @PostMapping("/campaigns")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea una bozza di newsletter")
    CampaignResponse createCampaign(@Valid @RequestBody CampaignRequest request) {
        return campaigns.create(request);
    }

    @PutMapping("/campaigns/{id}")
    @Operation(summary = "Modifica una bozza")
    CampaignResponse updateCampaign(@PathVariable UUID id, @Valid @RequestBody CampaignRequest request) {
        return campaigns.update(id, request);
    }

    @DeleteMapping("/campaigns/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una newsletter che non sta partendo")
    void deleteCampaign(@PathVariable UUID id) {
        campaigns.delete(id);
    }

    @PostMapping("/campaigns/preview")
    @Operation(summary = "Anteprima dell'email, senza salvarla")
    MailPreview previewCampaign(@Valid @RequestBody CampaignRequest request) {
        return campaigns.preview(request);
    }

    @PostMapping("/campaigns/{id}/test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda la newsletter di prova a un indirizzo")
    void testCampaign(@PathVariable UUID id, @Valid @RequestBody CampaignTestRequest request) {
        campaigns.test(id, request.email());
    }

    @PostMapping("/campaigns/{id}/schedule")
    @Operation(summary = "Manda la newsletter subito o alla data scelta")
    CampaignResponse scheduleCampaign(@PathVariable UUID id, @RequestBody CampaignScheduleRequest request) {
        return campaigns.schedule(id, request);
    }

    @PostMapping("/campaigns/{id}/cancel")
    @Operation(summary = "Ferma l'invio: prima della partenza la newsletter torna una bozza")
    CampaignResponse cancelCampaign(@PathVariable UUID id) {
        return campaigns.cancel(id);
    }

    @GetMapping("/cart-reminders")
    @Operation(summary = "Promemoria dei carrelli mandati e ordini recuperati")
    CartReminderPageResponse cartReminders(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return reminders.search(page, size);
    }
}
