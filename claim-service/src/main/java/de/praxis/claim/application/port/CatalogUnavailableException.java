package de.praxis.claim.application.port;

/** The catalogue could not be reached and the local replica did not help (maps to HTTP 503). */
public class CatalogUnavailableException extends RuntimeException {

    public CatalogUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
