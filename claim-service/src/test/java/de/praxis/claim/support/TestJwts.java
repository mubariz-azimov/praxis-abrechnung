package de.praxis.claim.support;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** MockMvc request post-processors that act as a user with a validated JWT. */
public final class TestJwts {

    private TestJwts() {
    }

    public static JwtRequestPostProcessor as(String username, String role) {
        return jwt()
                .jwt(token -> token.subject(username)
                        .claim("roles", List.of(role))
                        .claim("email", username + "@example.invalid"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    public static JwtRequestPostProcessor practice() {
        return as("praxis1", "PRACTICE");
    }

    public static JwtRequestPostProcessor reviewer() {
        return as("pruefer1", "REVIEWER");
    }

    public static JwtRequestPostProcessor admin() {
        return as("admin", "ADMIN");
    }
}
