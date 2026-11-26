package de.praxis.catalog.web;

import de.praxis.catalog.config.SecurityConfig;
import de.praxis.catalog.service.CatalogItemNotFoundException;
import de.praxis.catalog.service.CatalogItemView;
import de.praxis.catalog.service.CatalogService;
import de.praxis.catalog.service.UpsertResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CatalogItemController.class)
@Import(SecurityConfig.class)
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
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void readingWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/catalog/items")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminMayChangeTheCatalogue() throws Exception {
        mvc.perform(put("/api/catalog/items/03000").with(user("PRACTICE"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/catalog/items/03000").with(user("REVIEWER"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void getReturnsItem() throws Exception {
        given(catalogService.findByCode("03000")).willReturn(ITEM);

        mvc.perform(get("/api/catalog/items/03000").with(user("PRACTICE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceCents").value(1234));
    }

    @Test
    void unknownCodeReturns404ProblemDetail() throws Exception {
        given(catalogService.findByCode("99999")).willThrow(new CatalogItemNotFoundException("99999"));

        mvc.perform(get("/api/catalog/items/99999").with(user("REVIEWER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://praxis-abrechnung.example/problems/not-found"));
    }

    @Test
    void putCreatesWith201() throws Exception {
        given(catalogService.upsert(any())).willReturn(new UpsertResult(ITEM, true));

        mvc.perform(put("/api/catalog/items/03000").with(user("ADMIN")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void putUpdatesWith200() throws Exception {
        given(catalogService.upsert(any())).willReturn(new UpsertResult(ITEM, false));

        mvc.perform(put("/api/catalog/items/03000").with(user("ADMIN")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
    }

    @Test
    void invalidCodeOrBodyReturns400() throws Exception {
        mvc.perform(put("/api/catalog/items/12").with(user("ADMIN")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/catalog/items/03000").with(user("ADMIN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priceCents\": -1}"))
                .andExpect(status().isBadRequest());
    }

    private static JwtRequestPostProcessor user(String role) {
        return jwt().jwt(token -> token.subject(role.toLowerCase()).claim("roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
