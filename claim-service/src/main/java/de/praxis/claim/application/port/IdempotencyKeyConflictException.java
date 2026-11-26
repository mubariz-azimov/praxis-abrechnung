package de.praxis.claim.application.port;

public class IdempotencyKeyConflictException extends RuntimeException {

    public IdempotencyKeyConflictException(String key) {
        super("Idempotency-Key " + key + " was already used for another claim");
    }
}
