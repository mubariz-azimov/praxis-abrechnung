package de.praxis.catalog.service;

public record UpsertResult(CatalogItemView item, boolean created) {
}
