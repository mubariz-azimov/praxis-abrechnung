package de.praxis.claim.adapter.out.catalog;

import de.praxis.claim.application.port.CatalogUnavailableException;
import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.ServiceCode;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Fallback lookup when a code is missing from the local replica.
 * Retry (exponential backoff, limited) wraps the circuit breaker; Feign enforces connect/read timeouts.
 * When all attempts fail or the circuit is open, the fallback turns it into CatalogUnavailableException (HTTP 503).
 */
@Component
class CatalogFeignAdapter implements CatalogRemotePort {

    static final String RESILIENCE_INSTANCE = "catalog";

    private final CatalogFeignClient client;

    CatalogFeignAdapter(CatalogFeignClient client) {
        this.client = client;
    }

    @Override
    @Retry(name = RESILIENCE_INSTANCE, fallbackMethod = "catalogUnavailable")
    @CircuitBreaker(name = RESILIENCE_INSTANCE)
    public Optional<CatalogEntry> findByCode(ServiceCode code) {
        try {
            CatalogItemDto dto = client.findByCode(code.value());
            return Optional.of(toEntry(dto));
        } catch (FeignException.NotFound notFound) {
            return Optional.empty(); // a business answer, not a failure: does not count for the circuit
        }
    }

    Optional<CatalogEntry> catalogUnavailable(ServiceCode code, Throwable cause) {
        throw new CatalogUnavailableException("Catalogue lookup for " + code + " failed", cause);
    }

    private static CatalogEntry toEntry(CatalogItemDto dto) {
        return new CatalogEntry(new ServiceCode(dto.code()), Money.ofCents(dto.priceCents()), dto.validFrom(),
                dto.validTo(), dto.maxPerQuarter(), dto.version());
    }
}
