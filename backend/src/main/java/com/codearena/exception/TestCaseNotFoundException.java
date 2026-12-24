package com.codearena.exception;

public class TestCaseNotFoundException extends RuntimeException {

    public TestCaseNotFoundException(Long id) {
        super("Test case with ID " + id + " was not found.");
    }

    public TestCaseNotFoundException(Long id, Long problemId) {
        super("Test case with ID " + id + " was not found for problem " + problemId + ".");
    }
}

