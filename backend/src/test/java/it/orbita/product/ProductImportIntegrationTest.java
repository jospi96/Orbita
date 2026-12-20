package it.orbita.product;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import it.orbita.support.TestTokens;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Import CSV: l'anteprima non salva nulla, una riga sbagliata blocca tutto l'import. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductImportIntegrationTest {

    private static final String API = "/api/v1/catalog";

    /** Formato di Excel italiano: punto e virgola e virgola decimale. */
    private static final String CSV = """
            codice_prodotto;tipo;marchio;aliquota_iva;stato;categorie;titolo_it;descrizione_it;codice_variante;prezzo;attributi
            FELPA;FISICO;Orbita Wear;22;PUBBLICATO;Abbigliamento > Felpe;Felpa con cappuccio;"Cotone; garzato";FELPA-M;39,90;Taglia=M
            FELPA;;;22;;;;;FELPA-L;"39,90";Taglia=L
            EBOOK;VIRTUALE;;4;BOZZA;Libri;Manuale;;EBOOK;9.90;
            """;

    @Autowired
    MockMvc mvc;

    @Autowired
    TenantService tenants;

    private RequestPostProcessor manager;

    @BeforeEach
    void createShop() {
        UUID shop = tenants.create(new CreateTenantRequest(
                        "Negozio " + UUID.randomUUID(), Sector.RETAIL, Set.of(ModuleCode.ECOMMERCE)))
                .id();
        manager = TestTokens.staffOf(shop, "PRODUCTS_MANAGE");
    }

    @Test
    void previewReportsTheChangesWithoutSavingThenApplyCreatesEverything() throws Exception {
        upload("/import/preview", CSV)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(false))
                .andExpect(jsonPath("$.rows").value(3))
                .andExpect(jsonPath("$.productsCreated").value(2))
                .andExpect(jsonPath("$.variantsCreated").value(3))
                .andExpect(jsonPath("$.brandsCreated[0]").value("Orbita Wear"))
                .andExpect(jsonPath("$.attributeValuesCreated", containsInAnyOrder("Taglia=M", "Taglia=L")))
                .andExpect(jsonPath(
                        "$.categoriesCreated", containsInAnyOrder("Abbigliamento", "Abbigliamento > Felpe", "Libri")))
                .andExpect(jsonPath("$.errors", hasSize(0)));
        mvc.perform(get(API + "/products").with(manager))
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get(API + "/brands").with(manager)).andExpect(jsonPath("$", hasSize(0)));

        upload("/import", CSV).andExpect(jsonPath("$.applied").value(true));
        mvc.perform(get(API + "/products").param("q", "FELPA").with(manager))
                .andExpect(jsonPath("$.items[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$.items[0].variantCount").value(2))
                .andExpect(jsonPath("$.items[0].brandName").value("Orbita Wear"));

        // Un secondo import con gli stessi codici aggiorna invece di duplicare.
        upload("/import", CSV.replace("39,90", "35,00"))
                .andExpect(jsonPath("$.productsUpdated").value(2))
                .andExpect(jsonPath("$.variantsUpdated").value(3))
                .andExpect(jsonPath("$.productsCreated").value(0));
        mvc.perform(get(API + "/products").param("q", "FELPA").with(manager))
                .andExpect(jsonPath("$.items[0].maxPrice").value(35.00));
    }

    @Test
    void aWrongRowBlocksTheWholeImportAndIsReportedWithItsNumber() throws Exception {
        String csv = CSV + "PENNA;FISICO;;22;;;Penna;;PENNA-1;dieci euro;\n";

        upload("/import", csv)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(false))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].row").value(5));
        mvc.perform(get(API + "/products").with(manager))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void aReimportWithoutDescriptionKeepsTheSavedOne() throws Exception {
        upload("/import", CSV).andExpect(jsonPath("$.applied").value(true));
        upload("/import", CSV.replace("\"Cotone; garzato\"", ""))
                .andExpect(jsonPath("$.applied").value(true));

        String list = mvc.perform(get(API + "/products").param("q", "FELPA").with(manager))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = JsonPath.read(list, "$.items[0].id");
        mvc.perform(get(API + "/products/" + id).with(manager))
                .andExpect(jsonPath("$.translations[0].description").value("Cotone; garzato"));
    }

    @Test
    void everyRowWithoutProductCodeGetsItsOwnError() throws Exception {
        String csv = CSV + ";FISICO;;22;;;Penna;;PENNA-1;1,00;\n;FISICO;;22;;;Matita;;MATITA-1;1,00;\n";

        upload("/import/preview", csv)
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[*].row", containsInAnyOrder(5, 6)));
    }

    @Test
    void aFileWithoutTheRequiredColumnsIsRejected() throws Exception {
        upload("/import/preview", "codice;prezzo\nA;1\n")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRODUCT_INVALID_CSV"));
    }

    private ResultActions upload(String path, String csv) throws Exception {
        MockMultipartFile file =
                new MockMultipartFile("file", "catalogo.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        return mvc.perform(multipart(API + path).file(file).with(manager));
    }
}
