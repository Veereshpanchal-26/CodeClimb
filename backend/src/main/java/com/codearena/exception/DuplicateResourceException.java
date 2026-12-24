package com.codearena.exception;

/**
 * Thrown when attempting to register an account or create a resource
 * that conflicts with an existing unique value (e.g. email, username, problem title).
 */
public class DuplicateResourceException extends ConflictException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}

