package com.example.maidbooking.api;

import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestControllerAdvice
public class ApiExceptionHandler {
    public record ErrorResponse(String error, String message) {}

    @ExceptionHandler(NoSuchElementException.class) @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse missing(RuntimeException e) { return new ErrorResponse("not_found", e.getMessage()); }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class}) @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalid(Exception e) { return new ErrorResponse("invalid_request", e.getMessage()); }

    @ExceptionHandler(IllegalStateException.class) @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse conflict(RuntimeException e) { return new ErrorResponse("conflict", e.getMessage()); }
}
