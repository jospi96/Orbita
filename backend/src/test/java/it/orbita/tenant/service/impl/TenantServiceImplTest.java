package it.orbita.tenant.service.impl;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import it.orbita.support.TestEntities;
import it.orbita.tenant.dao.TenantRepository;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.event.TenantCreated;
import it.orbita.tenant.mapper.TenantMapper;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantServiceImplTest {

    @Mock
    TenantRepository tenants;

    @Mock
    ApplicationEventPublisher events;

    @Test
    void creatingATenantPublishesTenantCreatedWithDefaultModules() {
        when(tenants.save(any())).thenAnswer(call -> TestEntities.withRandomId(call.getArgument(0)));
        var service = new TenantServiceImpl(tenants, Mappers.getMapper(TenantMapper.class), events);

        var response = service.create(new CreateTenantRequest("Salone", Sector.HAIRDRESSER, null));

        var event = ArgumentCaptor.forClass(TenantCreated.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().tenantId()).isEqualTo(response.id());
        assertThat(event.getValue().modules()).isEqualTo(Set.of(ModuleCode.AGENDA));
        assertThat(response.sector()).isEqualTo(Sector.HAIRDRESSER);
    }
}
