package de.praxis.claim.config;

import de.praxis.claim.domain.rule.PlausibilityRule;
import de.praxis.claim.domain.rule.PlausibilityRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
class ApplicationConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    List<PlausibilityRule> plausibilityRules() {
        return PlausibilityRules.all();
    }

    /**
     * One virtual thread per task: cheap to create, no pool to size, ideal for blocking I/O.
     * The wrapper copies the caller's security context into each task, so the Feign fallback can
     * forward the user's token.
     */
    @Bean(destroyMethod = "close")
    ExecutorService plausibilityExecutor() {
        return new DelegatingSecurityContextExecutorService(Executors.newVirtualThreadPerTaskExecutor());
    }
}
