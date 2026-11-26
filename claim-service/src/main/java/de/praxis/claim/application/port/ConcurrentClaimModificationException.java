package de.praxis.claim.application.port;

/** Another transaction changed the claim first (optimistic locking, maps to HTTP 409). */
public class ConcurrentClaimModificationException extends RuntimeException {

    public ConcurrentClaimModificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
