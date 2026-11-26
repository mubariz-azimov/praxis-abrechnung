package de.praxis.claim.adapter.in.web;

import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Temporary (phase 1): reads the caller from demo headers. Replaced by the validated JWT in phase 3.
 */
@Component
class CurrentActorResolver {

    Actor resolve(HttpServletRequest request) {
        String id = request.getHeader("X-User-Id");
        String email = request.getHeader("X-User-Email");
        String role = request.getHeader("X-User-Role");
        if (id == null || role == null) {
            throw new MissingActorException();
        }
        return new Actor(id, email == null ? id + "@example.invalid" : email, ActorRole.valueOf(role));
    }

    static class MissingActorException extends RuntimeException {
        MissingActorException() {
            super("Caller identity missing");
        }
    }
}
