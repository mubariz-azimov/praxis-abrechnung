package de.praxis.claim.application.service;

import de.praxis.claim.application.port.PlausibilityViolationException;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ServiceCode;
import de.praxis.claim.domain.rule.PlausibilityRule;
import de.praxis.claim.domain.rule.RuleViolation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Runs the plausibility check on virtual threads: first the catalogue lookups per code (I/O-bound,
 * this is where parallelism pays off), then the rules. The rules are cheap and CPU-bound; running
 * them in parallel only shows the pattern for rules that might call other systems later.
 */
@Component
class PlausibilityCheckService {

    private final CatalogLookupService catalogLookup;
    private final List<PlausibilityRule> rules;

    PlausibilityCheckService(CatalogLookupService catalogLookup, List<PlausibilityRule> rules) {
        this.catalogLookup = catalogLookup;
        this.rules = List.copyOf(rules);
    }

    /** @return the catalogue snapshot used for the check, so prices can be frozen from the same data */
    CatalogSnapshot check(Claim claim) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CatalogSnapshot catalog = loadCatalog(claim, executor);
            List<RuleViolation> violations = evaluateRules(claim, catalog, executor);
            if (!violations.isEmpty()) {
                throw new PlausibilityViolationException(violations);
            }
            return catalog;
        }
    }

    private CatalogSnapshot loadCatalog(Claim claim, ExecutorService executor) {
        Map<ServiceCode, CompletableFuture<Optional<CatalogEntry>>> lookups = claim.distinctCodes().stream()
                .collect(Collectors.toMap(Function.identity(),
                        code -> CompletableFuture.supplyAsync(() -> catalogLookup.find(code), executor)));
        Map<ServiceCode, CatalogEntry> found = lookups.values().stream()
                .map(PlausibilityCheckService::join)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(CatalogEntry::code, Function.identity()));
        return new CatalogSnapshot(found);
    }

    private List<RuleViolation> evaluateRules(Claim claim, CatalogSnapshot catalog, ExecutorService executor) {
        List<CompletableFuture<List<RuleViolation>>> results = rules.stream()
                .map(rule -> CompletableFuture.supplyAsync(() -> rule.check(claim, catalog), executor))
                .toList();
        return results.stream().map(PlausibilityCheckService::join).flatMap(List::stream).toList();
    }

    /** Unwraps the CompletionException so callers see the original exception (e.g. catalogue unavailable). */
    private static <T> T join(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw e;
        }
    }
}
