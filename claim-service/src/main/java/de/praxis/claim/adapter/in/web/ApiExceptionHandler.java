package de.praxis.claim.adapter.in.web;

import de.praxis.claim.application.port.CatalogUnavailableException;
import de.praxis.claim.application.port.ClaimNotFoundException;
import de.praxis.claim.application.port.ConcurrentClaimModificationException;
import de.praxis.claim.application.port.IdempotencyKeyConflictException;
import de.praxis.claim.application.port.PlausibilityViolationException;
import de.praxis.claim.domain.DomainValidationException;
import de.praxis.claim.domain.InvalidStatusTransitionException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

/** Maps domain and application exceptions to RFC 9457 ProblemDetail responses. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String PROBLEM_BASE = "https://praxis-abrechnung.example/problems/";
    private static final String RETRY_AFTER_SECONDS = "30";

    @ExceptionHandler(ClaimNotFoundException.class)
    ProblemDetail notFound(ClaimNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Resource not found", ex.getMessage());
    }

    @ExceptionHandler(DomainValidationException.class)
    ProblemDetail invalid(DomainValidationException ex) {
        return problem(HttpStatus.BAD_REQUEST, "validation-failed", "Validation failed", ex.getMessage());
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    ProblemDetail invalidState(InvalidStatusTransitionException ex) {
        return problem(HttpStatus.CONFLICT, "invalid-state", "Operation not allowed in current status",
                ex.getMessage());
    }

    @ExceptionHandler({ConcurrentClaimModificationException.class, OptimisticLockingFailureException.class})
    ProblemDetail concurrent(RuntimeException ex) {
        return problem(HttpStatus.CONFLICT, "concurrent-modification", "Concurrent modification",
                "The claim was changed by someone else. Reload and try again.");
    }

    @ExceptionHandler(IdempotencyKeyConflictException.class)
    ProblemDetail idempotencyConflict(IdempotencyKeyConflictException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "idempotency-key-reused", "Idempotency key reused",
                ex.getMessage());
    }

    @ExceptionHandler(PlausibilityViolationException.class)
    ProblemDetail plausibility(PlausibilityViolationException ex) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "plausibility-failed",
                "Plausibility check failed", ex.getMessage());
        problem.setProperty("violations", ex.violations());
        return problem;
    }

    @ExceptionHandler(CatalogUnavailableException.class)
    ResponseEntity<ProblemDetail> catalogUnavailable(CatalogUnavailableException ex) {
        ProblemDetail problem = problem(HttpStatus.SERVICE_UNAVAILABLE, "catalog-unavailable",
                "Catalogue unavailable", "The service catalogue is temporarily unavailable. Try again later.");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
                .body(problem);
    }

    @ExceptionHandler(CurrentActorResolver.MissingActorException.class)
    ProblemDetail missingActor(CurrentActorResolver.MissingActorException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "unauthorized", "Unauthorized", ex.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE + type));
        problem.setTitle(title);
        return problem;
    }
}
