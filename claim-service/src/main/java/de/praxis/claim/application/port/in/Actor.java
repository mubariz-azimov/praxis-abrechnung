package de.praxis.claim.application.port.in;

/** The authenticated user calling a use case. For a practice, {@code id} is the practice ID. */
public record Actor(String id, String email, ActorRole role) {
}
