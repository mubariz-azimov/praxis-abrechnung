package de.praxis.claim.adapter.out.catalog;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableFeignClients(basePackageClasses = CatalogClientConfig.class)
class CatalogClientConfig {
}
