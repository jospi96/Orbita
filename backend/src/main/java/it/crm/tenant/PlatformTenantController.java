package it.crm.tenant;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API del Super Admin. TODO: proteggere con il ruolo SUPER_ADMIN. */
@RestController
@RequestMapping("/api/platform/tenants")
class PlatformTenantController {

    private final TenantService service;

    PlatformTenantController(TenantService service) {
        this.service = service;
    }

    record CreateTenantRequest(@NotBlank String name, @NotNull Sector sector, Set<ModuleCode> modules) {
    }

    record TenantDto(UUID id, String name, Sector sector, Set<ModuleCode> modules, boolean active) {
        static TenantDto of(Tenant t) {
            return new TenantDto(t.getId(), t.getName(), t.getSector(), t.getModules(), t.isActive());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TenantDto create(@Valid @RequestBody CreateTenantRequest request) {
        Set<ModuleCode> modules = request.modules() == null ? Set.of(ModuleCode.AGENDA) : request.modules();
        return TenantDto.of(service.create(request.name(), request.sector(), modules));
    }

    @GetMapping
    List<TenantDto> list() {
        return service.findAll().stream().map(TenantDto::of).toList();
    }
}
