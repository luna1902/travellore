package com.example.fp.controller;

import com.example.fp.exception.EmailAlreadyRegisteredException;
import com.example.fp.exception.InvalidCredentialsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RestControllerAdvice(assignableTypes = AuthController.class)
public class AuthExceptionHandler {

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ProblemDetail handleDuplicateEmail(EmailAlreadyRegisteredException exception) {
        return problem(HttpStatus.CONFLICT, "urn:travellore:problems:duplicate-email",
                "Email already registered", exception.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "urn:travellore:problems:invalid-credentials",
                "Invalid credentials", exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException exception) {
        Map<String, List<String>> errors = new TreeMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            List<String> messages = errors.computeIfAbsent(error.getField(), ignored -> new ArrayList<>());
            String message = error.getDefaultMessage() == null
                    ? "Invalid value" : error.getDefaultMessage();
            if (!messages.contains(message)) {
                messages.add(message);
            }
        }
        errors.values().forEach(messages -> messages.sort(String::compareTo));
        ProblemDetail detail = problem(HttpStatus.BAD_REQUEST, "urn:travellore:problems:validation",
                "Request validation failed", "One or more fields are invalid");
        detail.setProperty("errors", errors);
        return detail;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleMalformedRequest(HttpMessageNotReadableException exception) {
        return problem(HttpStatus.BAD_REQUEST, "urn:travellore:problems:malformed-request",
                "Malformed request", "Request body is invalid");
    }

    private ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(type));
        problem.setTitle(title);
        return problem;
    }
}
