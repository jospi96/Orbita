package it.orbita.ecommerce.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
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

import it.orbita.ecommerce.dto.CustomOrderStatusDto;
import it.orbita.ecommerce.dto.CustomStatusChangeRequest;
import it.orbita.ecommerce.dto.MarketplaceOption;
import it.orbita.ecommerce.dto.MarketplaceOrderCompletion;
import it.orbita.ecommerce.dto.OrderArticle;
import it.orbita.ecommerce.dto.OrderManagementResponse;
import it.orbita.ecommerce.dto.OrderNoteRequest;
import it.orbita.ecommerce.dto.OrderSettingsDto;
import it.orbita.ecommerce.dto.OrderStepRequest;
import it.orbita.ecommerce.dto.PickingListResponse;
import it.orbita.ecommerce.dto.RefundRequest;
import it.orbita.ecommerce.dto.ReturnDecisionRequest;
import it.orbita.ecommerce.dto.ReturnReceiptRequest;
import it.orbita.ecommerce.dto.SerialSwapRequest;
import it.orbita.ecommerce.dto.ShipmentRequest;
import it.orbita.ecommerce.dto.ShopReturnPageResponse;
import it.orbita.ecommerce.dto.ShopReturnResponse;
import it.orbita.ecommerce.dto.StockGapRequest;
import it.orbita.ecommerce.dto.VatRuleDto;
import it.orbita.ecommerce.model.ReturnStatus;
import it.orbita.ecommerce.service.MarketplaceOrderService;
import it.orbita.ecommerce.service.OrderFulfillmentService;
import it.orbita.ecommerce.service.OrderRefundService;
import it.orbita.ecommerce.service.OrderSettingsService;
import it.orbita.ecommerce.service.ShopReturnService;
import it.orbita.ecommerce.service.VatRuleService;
import it.orbita.shared.web.ApiPaths;

/** Evasione, resi, rimborsi e regole degli ordini (Admin/Manager con STOREFRONT_MANAGE). */
@RestController
@RequestMapping(ApiPaths.SHOP_ADMIN)
@Tag(name = "Negozio online - Evasione e resi")
@PreAuthorize("hasAuthority('ORDERS_MANAGE')")
class ShopFulfillmentController {

    private final OrderFulfillmentService fulfillment;
    private final OrderRefundService refunds;
    private final ShopReturnService returns;
    private final OrderSettingsService settings;
    private final VatRuleService vatRules;
    private final MarketplaceOrderService marketplaceOrders;

    ShopFulfillmentController(
            OrderFulfillmentService fulfillment,
            OrderRefundService refunds,
            ShopReturnService returns,
            OrderSettingsService settings,
            VatRuleService vatRules,
            MarketplaceOrderService marketplaceOrders) {
        this.marketplaceOrders = marketplaceOrders;
        this.vatRules = vatRules;
        this.fulfillment = fulfillment;
        this.refunds = refunds;
        this.returns = returns;
        this.settings = settings;
    }

    @GetMapping("/orders/{id}/management")
    @Operation(summary = "Ordine con storico, rimborsi, resi e azioni possibili")
    OrderManagementResponse order(@PathVariable UUID id) {
        return fulfillment.get(id);
    }

    @PostMapping("/orders/{id}/steps")
    @Operation(summary = "Fa avanzare l'ordine: in preparazione, pronto al ritiro, consegnato")
    OrderManagementResponse advance(@PathVariable UUID id, @Valid @RequestBody OrderStepRequest request) {
        return fulfillment.advance(id, request);
    }

    @PostMapping("/orders/{id}/shipments")
    @Operation(summary = "Aggiunge un collo spedito, con corriere e tracking, e avvisa il cliente")
    OrderManagementResponse ship(@PathVariable UUID id, @Valid @RequestBody ShipmentRequest request) {
        return fulfillment.ship(id, request);
    }

    @GetMapping("/orders/marketplaces")
    @Operation(summary = "Marketplace da cui sono arrivati ordini, con quanti sono da completare")
    List<MarketplaceOption> marketplaces() {
        return marketplaceOrders.marketplaces();
    }

    @GetMapping("/orders/articles")
    @Operation(summary = "Prodotti da abbinare a un articolo venduto su un marketplace")
    List<OrderArticle> orderArticles(@RequestParam String q) {
        return marketplaceOrders.articles(q);
    }

    @PutMapping("/orders/{id}/marketplace-data")
    @Operation(summary = "Aggiunge i dati che il marketplace non ha comunicato: cliente, indirizzo, prezzi, fattura")
    OrderManagementResponse completeMarketplaceOrder(
            @PathVariable UUID id, @Valid @RequestBody MarketplaceOrderCompletion request) {
        return marketplaceOrders.complete(id, request);
    }

    @PostMapping("/orders/{id}/marketplace-stock")
    @Operation(summary = "Riprova lo scarico della merce di un marketplace, o lo segna come gia' sistemato")
    OrderManagementResponse resolveMarketplaceStock(
            @PathVariable UUID id, @Valid @RequestBody StockGapRequest request) {
        return marketplaceOrders.resolveStock(id, request.unload());
    }

    @PutMapping("/orders/{id}/custom-status")
    @Operation(summary = "Applica uno stato dell'azienda, o lo toglie")
    OrderManagementResponse customStatus(@PathVariable UUID id, @Valid @RequestBody CustomStatusChangeRequest request) {
        return fulfillment.changeCustomStatus(id, request.statusId());
    }

    @PostMapping("/orders/{id}/notes")
    @Operation(summary = "Aggiunge una nota interna allo storico")
    OrderManagementResponse note(@PathVariable UUID id, @Valid @RequestBody OrderNoteRequest request) {
        return fulfillment.addNote(id, request.note());
    }

    @PutMapping("/orders/{id}/serials")
    @Operation(summary = "Cambia il pezzo con numero di serie da consegnare")
    OrderManagementResponse swapSerial(@PathVariable UUID id, @Valid @RequestBody SerialSwapRequest request) {
        return fulfillment.swapSerial(id, request);
    }

    @PostMapping("/orders/{id}/refunds")
    @Operation(summary = "Rimborsa tutto o parte dell'ordine")
    OrderManagementResponse refund(@PathVariable UUID id, @Valid @RequestBody RefundRequest request) {
        refunds.refund(id, request);
        return fulfillment.get(id);
    }

    @GetMapping("/picking-list")
    @Operation(summary = "Lista di prelievo per magazzino; senza ordini indicati prende tutti quelli da preparare")
    PickingListResponse pickingList(@RequestParam(required = false, defaultValue = "") List<UUID> orderId) {
        return fulfillment.pickingList(orderId);
    }

    @GetMapping("/returns")
    @Operation(summary = "Resi dal piu' recente")
    ShopReturnPageResponse returns(
            @RequestParam(required = false) @Nullable ReturnStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return returns.search(status, page, size);
    }

    @PostMapping("/returns/{id}/decision")
    @Operation(summary = "Approva o rifiuta un reso")
    ShopReturnResponse decide(@PathVariable UUID id, @Valid @RequestBody ReturnDecisionRequest request) {
        return returns.decide(id, request);
    }

    @PostMapping("/returns/{id}/receipt")
    @Operation(summary = "Registra il rientro della merce e la rimette in magazzino")
    ShopReturnResponse receive(@PathVariable UUID id, @Valid @RequestBody ReturnReceiptRequest request) {
        return returns.receive(id, request);
    }

    @PostMapping("/returns/{id}/refund")
    @Operation(summary = "Rimborsa un reso rientrato")
    ShopReturnResponse refundReturn(@PathVariable UUID id, @Valid @RequestBody RefundRequest request) {
        return returns.refund(id, request);
    }

    @GetMapping("/order-settings")
    @PreAuthorize("hasAnyAuthority('STOREFRONT_MANAGE', 'ORDERS_MANAGE')")
    @Operation(summary = "Regole di resi, account e avvisi")
    OrderSettingsDto settings() {
        return settings.get();
    }

    @PutMapping("/order-settings")
    @PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
    @Operation(summary = "Cambia le regole di resi, account e avvisi")
    OrderSettingsDto updateSettings(@Valid @RequestBody OrderSettingsDto request) {
        return settings.update(request);
    }

    @GetMapping("/vat-rules")
    @PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
    @Operation(summary = "Regole IVA per paese di destinazione")
    List<VatRuleDto> vatRules() {
        return vatRules.list();
    }

    @PutMapping("/vat-rules")
    @PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
    @Operation(summary = "Sostituisce le regole IVA; gli ordini gia' fatti non cambiano")
    List<VatRuleDto> updateVatRules(@RequestBody @Size(max = 250) List<@Valid VatRuleDto> request) {
        return vatRules.replace(request);
    }

    @GetMapping("/order-statuses")
    @PreAuthorize("hasAnyAuthority('STOREFRONT_MANAGE', 'ORDERS_MANAGE')")
    @Operation(summary = "Stati aggiunti dall'azienda")
    List<CustomOrderStatusDto> statuses() {
        return settings.statuses();
    }

    @PostMapping("/order-statuses")
    @PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Aggiunge uno stato dentro uno stato base")
    CustomOrderStatusDto createStatus(@Valid @RequestBody CustomOrderStatusDto request) {
        return settings.createStatus(request);
    }

    @PutMapping("/order-statuses/{id}")
    @PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
    @Operation(summary = "Modifica uno stato dell'azienda")
    CustomOrderStatusDto updateStatus(@PathVariable UUID id, @Valid @RequestBody CustomOrderStatusDto request) {
        return settings.updateStatus(id, request);
    }

    @DeleteMapping("/order-statuses/{id}")
    @PreAuthorize("hasAuthority('STOREFRONT_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina uno stato mai usato")
    void deleteStatus(@PathVariable UUID id) {
        settings.deleteStatus(id);
    }
}
