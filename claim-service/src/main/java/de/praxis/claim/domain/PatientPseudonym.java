package de.praxis.claim.domain;

/**
 * Pseudonymised patient ID created outside this system. No names are stored (data minimisation, NFR-07).
 */
public record PatientPseudonym(String value) {

    public PatientPseudonym {
        if (value == null || !value.matches("[A-Za-z0-9-]{8,64}")) {
            throw new DomainValidationException("Patient pseudonym must be 8-64 characters [A-Za-z0-9-]");
        }
    }
}
