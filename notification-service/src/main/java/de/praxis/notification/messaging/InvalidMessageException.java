package de.praxis.notification.messaging;

/** The message can never be processed; retrying is pointless, it goes straight to the DLT. */
public class InvalidMessageException extends RuntimeException {

    public InvalidMessageException(String message) {
        super(message);
    }
}
