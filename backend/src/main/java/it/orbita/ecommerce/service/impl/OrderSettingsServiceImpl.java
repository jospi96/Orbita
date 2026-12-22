package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.CustomOrderStatusRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.CustomOrderStatusDto;
import it.orbita.ecommerce.dto.OrderSettingsDto;
import it.orbita.ecommerce.entity.CustomOrderStatus;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.OrderSettingsService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class OrderSettingsServiceImpl implements OrderSettingsService {

    private final ShopSettingsRepository settings;
    private final CustomOrderStatusRepository statuses;
    private final ShopOrderRepository orders;
    private final ActivityLog activities;

    OrderSettingsServiceImpl(
            ShopSettingsRepository settings,
            CustomOrderStatusRepository statuses,
            ShopOrderRepository orders,
            ActivityLog activities) {
        this.settings = settings;
        this.statuses = statuses;
        this.orders = orders;
        this.activities = activities;
    }

    @Override
    public OrderSettingsDto get() {
        return toDto(current());
    }

    @Override
    @Transactional
    public OrderSettingsDto update(OrderSettingsDto request) {
        ShopSettings current = current();
        current.updateReturns(
                request.returnsEnabled(),
                request.returnDays(),
                request.refundShipping(),
                Strings.trimToNull(request.returnInstructions()));
        if (request.customerCancelMinutes() != null) {
            current.updateCustomerCancel(request.customerCancelMinutes());
        }
        current.updateAccounts(request.accountsEnabled(), Strings.trimToNull(request.googleClientId()));
        current.updateChannels(request.notifyEmail(), request.notifySms(), request.notifyWhatsapp());
        activities.record("ORDER_SETTINGS_CHANGED", "Impostazioni di ordini e resi modificate");
        return toDto(settings.save(current));
    }

    @Override
    public List<CustomOrderStatusDto> statuses() {
        return statuses.findAllByOrderByPositionAscNameAsc().stream()
                .map(OrderSettingsServiceImpl::toDto)
                .toList();
    }

    @Override
    @Transactional
    public CustomOrderStatusDto createStatus(CustomOrderStatusDto request) {
        requireFreeName(request.name(), null);
        CustomOrderStatus status = new CustomOrderStatus(request.name(), request.baseStatus());
        apply(status, request);
        return toDto(statuses.save(status));
    }

    @Override
    @Transactional
    public CustomOrderStatusDto updateStatus(UUID id, CustomOrderStatusDto request) {
        CustomOrderStatus status = find(id);
        requireFreeName(request.name(), id);
        if (status.getBaseStatus() != request.baseStatus()) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_ORDER_STATUS, "Lo stato base non si cambia: crea un altro stato");
        }
        apply(status, request);
        return toDto(status);
    }

    @Override
    @Transactional
    public void deleteStatus(UUID id) {
        CustomOrderStatus status = find(id);
        if (orders.existsByCustomStatusId(id)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_ORDER_STATUS,
                    "Lo stato \"" + status.getName() + "\" e' usato da qualche ordine: disattivalo");
        }
        statuses.delete(status);
    }

    static CustomOrderStatusDto toDto(CustomOrderStatus status) {
        return new CustomOrderStatusDto(
                status.getId(),
                status.getName(),
                status.getBaseStatus(),
                status.getColor(),
                status.isVisibleToCustomer(),
                status.getPosition(),
                status.isActive());
    }

    private static void apply(CustomOrderStatus status, CustomOrderStatusDto request) {
        status.update(
                request.name(), request.color(), request.visibleToCustomer(), request.position(), request.active());
    }

    private void requireFreeName(String name, @Nullable UUID own) {
        boolean taken = statuses.findAllByOrderByPositionAscNameAsc().stream()
                .anyMatch(other -> other.getName().equalsIgnoreCase(name.trim())
                        && !other.getId().equals(own));
        if (taken) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.DUPLICATE_NAME, "C'e' gia' uno stato con il nome \"" + name.trim() + "\"");
        }
    }

    private CustomOrderStatus find(UUID id) {
        return statuses.findById(id).orElseThrow(() -> new ResourceNotFoundException("Stato", id));
    }

    private ShopSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
    }

    private static OrderSettingsDto toDto(ShopSettings settings) {
        return new OrderSettingsDto(
                settings.isReturnsEnabled(),
                settings.getReturnDays(),
                settings.isRefundShipping(),
                settings.getReturnInstructions(),
                settings.isAccountsEnabled(),
                settings.getGoogleClientId(),
                settings.isNotifyEmail(),
                settings.isNotifySms(),
                settings.isNotifyWhatsapp(),
                settings.getCustomerCancelMinutes());
    }
}
