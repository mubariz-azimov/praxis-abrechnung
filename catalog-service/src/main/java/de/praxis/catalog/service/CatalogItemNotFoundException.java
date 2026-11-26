package de.praxis.catalog.service;

public class CatalogItemNotFoundException extends RuntimeException {

    public CatalogItemNotFoundException(String code) {
        super("Catalog item " + code + " not found");
    }
}
