package it.orbita.extension.service.impl;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.extension.dao.TenantExtensionRepository;
import it.orbita.extension.dto.ExtensionResponse;
import it.orbita.extension.dto.ExtensionSettingResponse;
import it.orbita.extension.dto.UpdateExtensionRequest;
import it.orbita.extension.entity.TenantExtension;
import it.orbita.extension.exception.ExtensionErrorCode;
import it.orbita.extension.model.ExtensionType;
import it.orbita.extension.service.ExtensionService;
import it.orbita.extension.spi.ExtensionProvider;
import it.orbita.extension.spi.ExtensionSetting;
import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Strings;

/**
 * Registro delle estensioni: unisce i provider dichiarati dai moduli con lo stato salvato per
 * l'azienda corrente.
 */
@Service
@Transactional(readOnly = true)
class ExtensionServiceImpl implements ExtensionService {

    private static final String CODE_PATTERN = "[A-Z][A-Z0-9_]{1,99}";

    private final Map<String, ExtensionProvider> providers;
    private final TenantExtensionRepository extensions;
    private final ApplicationEventPublisher events;

    ExtensionServiceImpl(
            List<ExtensionProvider> providers, TenantExtensionRepository extensions, ApplicationEventPublisher events) {
        this.providers = index(providers);
        this.extensions = extensions;
        this.events = events;
    }

    @Override
    public List<ExtensionResponse> list(@Nullable ExtensionType type) {
        Map<String, TenantExtension> saved = extensions.findAllByOrderByCodeAsc().stream()
                .collect(Collectors.toMap(TenantExtension::getCode, Function.identity()));
        return providers.values().stream()
                .filter(provider -> type == null || provider.type() == type)
                .sorted(Comparator.comparing(ExtensionProvider::type).thenComparing(ExtensionProvider::displayName))
                .map(provider -> toResponse(provider, saved.get(provider.code())))
                .toList();
    }

    @Override
    @Transactional
    public ExtensionResponse update(String code, UpdateExtensionRequest request) {
        ExtensionProvider provider = provider(code);
        TenantExtension extension =
                extensions.findByCode(provider.code()).orElseGet(() -> new TenantExtension(provider.code()));
        Map<String, String> settings = merge(provider, extension.getSettings(), request.settingsOrEmpty());
        if (request.enabled()) {
            requireMandatorySettings(provider, settings);
        }
        extension.configure(request.enabled(), settings);
        extensions.save(extension);
        events.publishEvent(new ActivityRecorded(
                "EXTENSION_CHANGED",
                provider.displayName() + (request.enabled() ? " attivata" : " disattivata"),
                TenantContext.current().orElse(null)));
        return toResponse(provider, extension);
    }

    @Override
    public boolean isEnabled(String code) {
        return providers.containsKey(code)
                && extensions.findByCode(code).map(TenantExtension::isEnabled).orElse(false);
    }

    @Override
    public Optional<Map<String, String>> configuration(String code) {
        if (!providers.containsKey(code)) {
            return Optional.empty();
        }
        return extensions.findByCode(code).filter(TenantExtension::isEnabled).map(TenantExtension::getSettings);
    }

    private ExtensionProvider provider(String code) {
        ExtensionProvider provider = providers.get(code);
        if (provider == null) {
            throw new ResourceNotFoundException("Estensione", code);
        }
        return provider;
    }

    /**
     * Applica i valori inviati a quelli salvati. Un segreto vuoto mantiene il valore salvato; un
     * parametro normale vuoto viene tolto. Chiavi non dichiarate dal provider sono rifiutate.
     */
    private static Map<String, String> merge(
            ExtensionProvider provider, Map<String, String> saved, Map<String, String> sent) {
        Map<String, ExtensionSetting> declared =
                provider.settings().stream().collect(Collectors.toMap(ExtensionSetting::key, Function.identity()));
        sent.keySet().stream()
                .filter(key -> !declared.containsKey(key))
                .findFirst()
                .ifPresent(key -> {
                    throw new BusinessRuleException(
                            ExtensionErrorCode.UNKNOWN_SETTING, "Parametro sconosciuto per l'estensione: " + key);
                });
        Map<String, String> merged = new HashMap<>();
        for (ExtensionSetting setting : provider.settings()) {
            String value = Strings.trimToNull(sent.get(setting.key()));
            if (value == null && setting.secret()) {
                value = saved.get(setting.key());
            }
            if (value != null) {
                merged.put(setting.key(), value);
            }
        }
        return merged;
    }

    private static void requireMandatorySettings(ExtensionProvider provider, Map<String, String> settings) {
        provider.settings().stream()
                .filter(ExtensionSetting::required)
                .filter(setting -> !settings.containsKey(setting.key()))
                .findFirst()
                .ifPresent(setting -> {
                    throw new BusinessRuleException(
                            ExtensionErrorCode.MISSING_SETTING, "Manca il parametro \"" + setting.label() + "\"");
                });
    }

    private static ExtensionResponse toResponse(ExtensionProvider provider, @Nullable TenantExtension saved) {
        Map<String, String> values = saved == null ? Map.of() : saved.getSettings();
        List<ExtensionSettingResponse> settings = provider.settings().stream()
                .map(setting -> new ExtensionSettingResponse(
                        setting.key(),
                        setting.label(),
                        setting.secret(),
                        setting.required(),
                        setting.secret() ? null : values.get(setting.key()),
                        values.containsKey(setting.key())))
                .toList();
        return new ExtensionResponse(
                provider.code(),
                provider.type(),
                provider.displayName(),
                provider.description(),
                saved != null && saved.isEnabled(),
                settings);
    }

    private static Map<String, ExtensionProvider> index(List<ExtensionProvider> providers) {
        Map<String, ExtensionProvider> byCode = new LinkedHashMap<>();
        for (ExtensionProvider provider : providers) {
            if (!provider.code().matches(CODE_PATTERN)) {
                throw new IllegalStateException("Codice di estensione non valido: " + provider.code());
            }
            ExtensionProvider previous = byCode.putIfAbsent(provider.code(), provider);
            if (previous != null) {
                throw new IllegalStateException("Due estensioni con lo stesso codice: " + provider.code());
            }
        }
        return Map.copyOf(byCode);
    }
}
