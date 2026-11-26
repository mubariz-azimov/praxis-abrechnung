package de.praxis.catalog.web;

import de.praxis.catalog.service.CatalogItemNotFoundException;
import de.praxis.catalog.service.CatalogItemView;
import de.praxis.catalog.service.CatalogService;
import de.praxis.catalog.service.UpsertResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CatalogItemController.class)
class CatalogItemControllerTest {

    private static final CatalogItemView ITEM = new CatalogItemView("03000", "Pauschale", 1234,
            LocalDate.of(2026, 1, 1), null, 1, 0);
    private static final String BODY = """
            {"description": "Pauschale", "priceCents": 1234, "validFrom": "2026-01-01", "maxPerQuarter": 1}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CatalogService catalogService;

    @Test
    void getReturnsItem() throws Exception {
        given(catalogService.findByCode("03000")).willReturn(ITEM);

        mvc.perform(get("/api/catalog/items/03000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceCents").value(1234));
    }

    @Test
    void unknownCodeReturns404ProblemDetail() throws Exception {
        given(catalogService.findByCode("99999")).willThrow(new CatalogItemNotFoundException("99999"));

        mvc.perform(get("/api/catalog/items/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://praxis-abrechnung.example/problems/not-found"));
    }

    @Test
    void putCreatesWith201() throws Exception {
        given(catalogService.upsert(any())).willReturn(new UpsertResult(ITEM, true));

        mvc.perform(put("/api/catalog/items/03000").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void putUpdatesWith200() throws Exception {
        given(catalogService.upsert(any())).willReturn(new UpsertResult(ITEM, false));

        mvc.perform(put("/api/catalog/items/03000").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
    }

    @Test
    void invalidCodeOrBodyReturns400() throws Exception {
        mvc.perform(put("/api/catalog/items/12").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/catalog/items/03000").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priceCents\": -1}"))
                .andExpect(status().isBadRequest());
    }
}
