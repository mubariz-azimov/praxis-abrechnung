package de.praxis.catalog.web;

import de.praxis.catalog.service.CatalogItemNotFoundException;
import de.praxis.catalog.service.InvalidCatalogItemException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;

/** Central error handling: every error is an RFC 9457 ProblemDetail. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String PROBLEM_BASE = "https://praxis-abrechnung.example/problems/";

    @ExceptionHandler(CatalogItemNotFoundException.class)
    ProblemDetail handleNotFound(CatalogItemNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Resource not found", ex.getMessage());
    }

    @ExceptionHandler(InvalidCatalogItemException.class)
    ProblemDetail handleInvalid(InvalidCatalogItemException ex) {
        return problem(HttpStatus.BAD_REQUEST, "validation-failed", "Validation failed", ex.getMessage());
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE + type));
        problem.setTitle(title);
        return problem;
    }
}
