package de.praxis.claim.adapter.in.web;

import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.List;

/** Turns the validated JWT into the application's Actor. The practice ID is the token subject. */
@Component
class CurrentActorResolver {

    Actor resolve(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        ActorRole role = roles != null && roles.contains(ActorRole.REVIEWER.name())
                ? ActorRole.REVIEWER
                : ActorRole.PRACTICE;
        return new Actor(jwt.getSubject(), jwt.getClaimAsString("email"), role);
    }
}
