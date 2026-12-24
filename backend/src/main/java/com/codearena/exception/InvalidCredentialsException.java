package com.codearena.exception;

/**
 * InvalidCredentialsException
 * 
 * Thrown when student login fails due to incorrect identifier (email/username)
 * or incorrect password. GlobalExceptionHandler catches this and returns HTTP 401 UNAUTHORIZED.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}

