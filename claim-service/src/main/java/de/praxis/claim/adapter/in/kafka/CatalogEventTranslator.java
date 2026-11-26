package de.praxis.claim.adapter.in.kafka;

import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.ServiceCode;

/** Anti-corruption layer: translates the catalogue's published language into our own model. */
final class CatalogEventTranslator {

    private CatalogEventTranslator() {
    }

    static CatalogEntry toCatalogEntry(CatalogItemChangedMessage.Payload payload) {
        return new CatalogEntry(new ServiceCode(payload.code()), Money.ofCents(payload.priceCents()),
                payload.validFrom(), payload.validTo(), payload.maxPerQuarter(), payload.version());
    }
}
