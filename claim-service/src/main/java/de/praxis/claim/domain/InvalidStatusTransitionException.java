package de.praxis.claim.domain;

/** The requested operation is not allowed in the claim's current status (maps to HTTP 409). */
public class InvalidStatusTransitionException extends RuntimeException {

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
