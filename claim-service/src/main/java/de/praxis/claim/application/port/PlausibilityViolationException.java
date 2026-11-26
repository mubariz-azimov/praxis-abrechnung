package de.praxis.claim.application.port;

import de.praxis.claim.domain.rule.RuleViolation;

import java.util.List;

public class PlausibilityViolationException extends RuntimeException {

    private final List<RuleViolation> violations;

    public PlausibilityViolationException(List<RuleViolation> violations) {
        super(violations.size() + " rule(s) violated");
        this.violations = List.copyOf(violations);
    }

    public List<RuleViolation> violations() {
        return violations;
    }
}
