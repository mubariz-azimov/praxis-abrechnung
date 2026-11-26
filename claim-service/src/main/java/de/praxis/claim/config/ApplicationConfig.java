package de.praxis.claim.config;

import de.praxis.claim.domain.rule.PlausibilityRule;
import de.praxis.claim.domain.rule.PlausibilityRules;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;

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
}
