package de.praxis.catalog.service;

public class InvalidCatalogItemException extends RuntimeException {

    public InvalidCatalogItemException(String message) {
        super(message);
    }
}
