package de.praxis.claim.domain;

/** A value or command violates a domain rule (maps to HTTP 400). */
public class DomainValidationException extends RuntimeException {

    public DomainValidationException(String message) {
        super(message);
    }
}
