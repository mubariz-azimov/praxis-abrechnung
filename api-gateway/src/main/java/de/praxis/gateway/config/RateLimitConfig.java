package de.praxis.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.security.Principal;
import java.util.Optional;

@Configuration
class RateLimitConfig {

    /**
     * One token bucket per user (JWT subject). Anonymous requests (login) are limited per client IP.
     * The buckets live in Redis, so all gateway replicas share them.
     */
    @Bean
    KeyResolver userKeyResolver() {
        return exchange -> exchange.getPrincipal()
                .map(Principal::getName)
                .map(name -> "user:" + name)
                .switchIfEmpty(Mono.fromSupplier(() -> "ip:" + Optional.ofNullable(exchange.getRequest()
                        .getRemoteAddress()).map(InetSocketAddress::getHostString).orElse("unknown")));
    }
}
