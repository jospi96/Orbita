package it.orbita.customer.controller;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.tenancy.TenantFilter;
import it.orbita.support.TestTokens;
import it.orbita.support.WebTestConfig;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
@Import(WebTestConfig.class)
class CustomerControllerTest {

    private static final String URL = "/api/v1/customers/identify";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    CustomerService customers;

    @Test
    void privacyConsentIsMandatory() throws Exception {
        mvc.perform(post(URL)
                        .header(TenantFilter.HEADER, TestTokens.TENANT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"firstName": "Giulia", "lastName": "Rossi", "phone": "3331234567", "privacyConsent": false}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("privacyConsent"));
    }

    @Test
    void identifiedCustomerIsReturnedWithoutContacts() throws Exception {
        var id = UUID.randomUUID();
        when(customers.identify(any())).thenReturn(new CustomerResponse(id, "Giulia", "Rossi", false, false));

        mvc.perform(post(URL)
                        .header(TenantFilter.HEADER, TestTokens.TENANT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"firstName": "Giulia", "lastName": "Rossi", "phone": "3331234567", "privacyConsent": true}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.phone").doesNotExist());
    }
}
