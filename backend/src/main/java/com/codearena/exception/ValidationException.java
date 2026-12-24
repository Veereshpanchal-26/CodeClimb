package com.codearena.exception;

/**
 * Thrown when user input fails business validation criteria
 * (e.g., blank fields, invalid email format, mismatched passwords).
 */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}

