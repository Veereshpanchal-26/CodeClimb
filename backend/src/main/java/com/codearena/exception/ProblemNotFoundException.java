package com.codearena.exception;

public class ProblemNotFoundException extends RuntimeException {

    public ProblemNotFoundException(Long id) {
        super("Problem with ID " + id + " was not found.");
    }
}
