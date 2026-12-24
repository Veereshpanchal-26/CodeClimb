package com.codearena.exception;

/**
 * ConflictException
 * 
 * Thrown when a requested business operation conflicts with the current state of a resource,
 * such as creating/updating a problem with a duplicate title, or attempting to delete a problem
 * that is referenced by existing student submissions.
 * Maps to HTTP 409 Conflict.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}

