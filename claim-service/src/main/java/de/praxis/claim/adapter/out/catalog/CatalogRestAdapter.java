package de.praxis.claim.adapter.out.catalog;

import de.praxis.claim.application.port.CatalogUnavailableException;
import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.ServiceCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/** Temporary synchronous adapter (phase 1). Replaced by replica + Feign with Resilience4j in phase 2. */
@Component
class CatalogRestAdapter implements CatalogRemotePort {

    private final RestClient restClient;

    CatalogRestAdapter(RestClient.Builder builder, CatalogClientProperties properties) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
    }

    @Override
    public Optional<CatalogEntry> findByCode(ServiceCode code) {
        try {
            CatalogItemDto dto = restClient.get().uri("/api/catalog/items/{code}", code.value())
                    .retrieve().body(CatalogItemDto.class);
            return Optional.ofNullable(dto).map(CatalogRestAdapter::toEntry);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                return Optional.empty();
            }
            throw new CatalogUnavailableException("Catalogue request failed", e);
        } catch (RestClientException e) {
            throw new CatalogUnavailableException("Catalogue not reachable", e);
        }
    }

    private static CatalogEntry toEntry(CatalogItemDto dto) {
        return new CatalogEntry(new ServiceCode(dto.code()), Money.ofCents(dto.priceCents()), dto.validFrom(),
                dto.validTo(), dto.maxPerQuarter(), dto.version());
    }
}
