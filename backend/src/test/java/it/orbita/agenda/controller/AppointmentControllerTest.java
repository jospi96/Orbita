package it.orbita.agenda.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import it.orbita.agenda.dto.AppointmentLineResponse;
import it.orbita.agenda.dto.AppointmentResponse;
import it.orbita.agenda.exception.AgendaErrorCode;
import it.orbita.agenda.model.AppointmentStatus;
import it.orbita.agenda.model.BookingChannel;
import it.orbita.agenda.service.BookingService;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.support.TestTokens;
import it.orbita.support.WebTestConfig;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AppointmentController.class)
@Import(WebTestConfig.class)
class AppointmentControllerTest {

    private static final String URL = "/api/v1/agenda/appointments";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    BookingService booking;

    @MockitoBean
    CustomerAccountService customers;

    private final UUID id = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();
    private final UUID location = UUID.randomUUID();
    private final UUID operator = UUID.randomUUID();
    private final UUID service = UUID.randomUUID();

    @Test
    void validBookingReturns201WithTheAppointment() throws Exception {
        when(booking.book(any())).thenReturn(appointment());

        mvc.perform(post(URL)
                        .header(TenantFilter.HEADER, TestTokens.TENANT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.lines[0].serviceName").value("Taglio"));
    }

    @Test
    void invalidBookingReturnsProblemDetailsWithFieldErrors() throws Exception {
        mvc.perform(post(URL)
                        .header(TenantFilter.HEADER, TestTokens.TENANT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceIds\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.type").value("urn:orbita:problem:validation-failed"))
                .andExpect(jsonPath("$.errors[?(@.field == 'customerId')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'serviceIds')]").exists());
        verifyNoInteractions(booking);
    }

    @Test
    void businessRuleViolationKeepsItsCodeAndStatus() throws Exception {
        when(booking.book(any()))
                .thenThrow(new BusinessRuleException(AgendaErrorCode.SLOT_NOT_AVAILABLE, "Orario non disponibile"));

        mvc.perform(post(URL)
                        .header(TenantFilter.HEADER, TestTokens.TENANT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AGENDA_SLOT_NOT_AVAILABLE"))
                .andExpect(jsonPath("$.detail").value("Orario non disponibile"))
                .andExpect(jsonPath("$.timestamp").value(WebTestConfig.NOW.toString()));
    }

    @Test
    void missingAppointmentReturns404() throws Exception {
        when(booking.get(id)).thenThrow(new ResourceNotFoundException("Appuntamento", id));

        mvc.perform(get(URL + "/{id}", id).with(TestTokens.staff("AGENDA_VIEW_ALL")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void malformedIdReturns400WithACode() throws Exception {
        mvc.perform(get(URL + "/not-a-uuid").with(TestTokens.staff("AGENDA_VIEW_ALL")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").exists());
    }

    @Test
    void unexpectedErrorsDoNotLeakDetails() throws Exception {
        when(booking.get(id)).thenThrow(new IllegalStateException("password=segreta"));

        mvc.perform(get(URL + "/{id}", id).with(TestTokens.staff("AGENDA_VIEW_ALL")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("Errore interno: riprovare piu' tardi"));
    }

    @Test
    void anonymousRequestWithoutTenantIsRejected() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TENANT_REQUIRED"));
    }

    @Test
    void appointmentDetailsRequireLogin() throws Exception {
        mvc.perform(get(URL + "/{id}", id).header(TenantFilter.HEADER, TestTokens.TENANT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void staffWithoutThePermissionGets403() throws Exception {
        mvc.perform(post(URL + "/{id}/reject", id)
                        .with(TestTokens.staff("ROLE_OPERATOR", "AGENDA_EDIT_OWN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"chiuso\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        verifyNoInteractions(booking);
    }

    @Test
    void whoHasOnlyTheirOwnAgendaCannotTouchOtherAppointments() throws Exception {
        doThrow(new OrbitaException(CommonErrorCode.ACCESS_DENIED, "Non tuo"))
                .when(booking)
                .requireOwnAppointment(eq(id), any());
        for (String action : List.of("cancel", "reconfirm", "no-show")) {
            mvc.perform(post(URL + "/{id}/" + action, id).with(TestTokens.staff("AGENDA_EDIT_OWN")))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(URL + "/{id}", id).with(TestTokens.staff("AGENDA_EDIT_OWN")))
                .andExpect(status().isForbidden());

        mvc.perform(post(URL + "/{id}/cancel", id).with(TestTokens.staff("AGENDA_EDIT_ALL")))
                .andExpect(status().isOk());
        verify(booking).cancel(id, false);
        verify(booking, never()).reconfirm(any());
        verify(booking, never()).markNoShow(any());
    }

    @Test
    void staffCannotWorkOnAnotherTenant() throws Exception {
        mvc.perform(get(URL + "/{id}", id)
                        .with(TestTokens.staff("AGENDA_VIEW_ALL"))
                        .header(TenantFilter.HEADER, UUID.randomUUID()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_MISMATCH"));
    }

    @Test
    void superAdminChoosesTheTenantWithTheHeader() throws Exception {
        when(booking.get(id)).thenReturn(appointment());

        mvc.perform(get(URL + "/{id}", id).with(TestTokens.superAdmin()).header(TenantFilter.HEADER, UUID.randomUUID()))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousCannotBookAsStaffOrForceASlot() throws Exception {
        String staffBooking = validBody().replace("\"WEB\"", "\"STAFF\"");
        mvc.perform(post(URL)
                        .header(TenantFilter.HEADER, TestTokens.TENANT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(staffBooking))
                .andExpect(status().isUnauthorized());
        String forced = validBody().replace("\"channel\"", "\"force\": true, \"channel\"");
        mvc.perform(post(URL)
                        .with(TestTokens.staff("AGENDA_EDIT_ALL"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(forced))
                .andExpect(status().isForbidden());
        verifyNoInteractions(booking);
    }

    private String validBody() {
        return """
                {"customerId": "%s", "locationId": "%s", "operatorId": "%s",
                 "startsAt": "2027-01-12T09:00:00Z", "serviceIds": ["%s"], "channel": "WEB"}
                """.formatted(customer, location, operator, service);
    }

    private AppointmentResponse appointment() {
        Instant start = Instant.parse("2027-01-12T09:00:00Z");
        return new AppointmentResponse(
                id,
                customer,
                location,
                operator,
                start,
                start.plusSeconds(2700),
                AppointmentStatus.CONFIRMED,
                BookingChannel.WEB,
                start,
                null,
                false,
                List.of(new AppointmentLineResponse(service, "Taglio", 45, new BigDecimal("30.00"))));
    }
}
