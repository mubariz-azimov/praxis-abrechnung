package de.praxis.auth.web;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import de.praxis.auth.support.PostgresTestcontainer;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
class AuthFlowIntegrationTest {

    private static final String COOKIE = "refresh_token";

    @Autowired
    private MockMvc mvc;

    @Test
    void loginReturnsRs256TokenVerifiableWithJwksAndHttpOnlyCookie() throws Exception {
        MvcResult login = login("praxis1", "praxis1-demo");

        String accessToken = com.jayway.jsonpath.JsonPath.read(login.getResponse().getContentAsString(),
                "$.accessToken");
        String jwks = mvc.perform(get("/api/auth/jwks")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        RSAKey publicKey = JWKSet.parse(jwks).getKeys().getFirst().toRSAKey();
        Jwt jwt = NimbusJwtDecoder.withPublicKey(publicKey.toRSAPublicKey()).build().decode(accessToken);

        assertThat(jwt.getSubject()).isEqualTo("praxis1");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("PRACTICE");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("praxis1@praxis.example");
        assertThat(publicKey.isPrivate()).isFalse();

        Cookie cookie = login.getResponse().getCookie(COOKIE);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Strict");
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"praxis1\", \"password\": \"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("https://praxis-abrechnung.example/problems/invalid-credentials"));
    }

    @Test
    void refreshRotatesTheRefreshToken() throws Exception {
        String first = refreshCookie(login("pruefer1", "pruefer1-demo"));

        MvcResult refreshed = refresh(first).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("REVIEWER")).andReturn();

        assertThat(refreshCookie(refreshed)).isNotBlank().isNotEqualTo(first);
    }

    @Test
    void reusingAnOldRefreshTokenRevokesTheWholeFamily() throws Exception {
        String first = refreshCookie(login("praxis1", "praxis1-demo"));
        String second = refreshCookie(refresh(first).andExpect(status().isOk()).andReturn());

        refresh(first).andExpect(status().isUnauthorized());   // stolen copy is replayed
        refresh(second).andExpect(status().isUnauthorized());  // the legitimate token is now revoked too
    }

    @Test
    void logoutRevokesTheRefreshTokenAndClearsTheCookie() throws Exception {
        String token = refreshCookie(login("admin", "admin-demo"));

        MvcResult logout = mvc.perform(post("/api/auth/logout").cookie(new Cookie(COOKIE, token)))
                .andExpect(status().isNoContent()).andReturn();

        assertThat(logout.getResponse().getCookie(COOKIE).getMaxAge()).isZero();
        refresh(token).andExpect(status().isUnauthorized());
    }

    private MvcResult login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
    }

    private org.springframework.test.web.servlet.ResultActions refresh(String token) throws Exception {
        return mvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, token)));
    }

    private static String refreshCookie(MvcResult result) {
        return result.getResponse().getCookie(COOKIE).getValue();
    }
}
