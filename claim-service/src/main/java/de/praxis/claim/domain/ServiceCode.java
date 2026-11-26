package de.praxis.claim.domain;

/** Five-digit code of a billable service, e.g. {@code 03000}. */
public record ServiceCode(String value) {

    public ServiceCode {
        if (value == null || !value.matches("\\d{5}")) {
            throw new DomainValidationException("Service code must have exactly 5 digits, was: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
