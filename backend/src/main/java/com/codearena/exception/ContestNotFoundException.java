package com.codearena.exception;

/**
 * Thrown when a requested coding contest does not exist or is not visible to the caller.
 */
public class ContestNotFoundException extends RuntimeException {

    public ContestNotFoundException(Long contestId) {
        super("Contest not found with ID: " + contestId);
    }

    public ContestNotFoundException(String message) {
        super(message);
    }
}
