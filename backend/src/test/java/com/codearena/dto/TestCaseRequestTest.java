package com.codearena.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TestCaseRequest Validation Tests
 * 
 * Verifies Bean Validation constraints for TestCaseRequest DTO:
 * - inputData required (not null); empty string allowed for no-input problems.
 * - expectedOutput required and non-blank.
 * - hidden boolean required.
 * - sortOrder non-negative (>= 0).
 * - Exact preservation of multiline input and expected output without trimming.
 */
class TestCaseRequestTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private TestCaseRequest createValidRequest() {
        return new TestCaseRequest("3 5", "8", false, 0);
    }

    @Test
    @DisplayName("Valid sample test case passes validation")
    void testValidSampleTestCasePasses() {
        TestCaseRequest request = new TestCaseRequest("3 5", "8", false, 0);
        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty(), "Expected no violations for valid sample test case, but found: " + violations);
        assertFalse(request.isHidden());
        assertEquals("3 5", request.getInputData());
        assertEquals("8", request.getExpectedOutput());
        assertEquals(0, request.getSortOrder());
    }

    @Test
    @DisplayName("Valid hidden test case passes validation")
    void testValidHiddenTestCasePasses() {
        TestCaseRequest request = new TestCaseRequest("100 200", "300", true, 5);
        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty(), "Expected no violations for valid hidden test case, but found: " + violations);
        assertTrue(request.isHidden());
        assertEquals("100 200", request.getInputData());
        assertEquals("300", request.getExpectedOutput());
        assertEquals(5, request.getSortOrder());
    }

    @Test
    @DisplayName("Missing (null) inputData fails validation")
    void testMissingInputDataFails() {
        TestCaseRequest request = createValidRequest();
        request.setInputData(null);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("inputData") &&
                v.getMessage().contains("Input data is required")
        ));
    }

    @Test
    @DisplayName("Empty string inputData passes validation for no-input problems")
    void testEmptyInputDataPasses() {
        TestCaseRequest request = createValidRequest();
        request.setInputData("");

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty(), "Expected empty inputData to pass validation, but found: " + violations);
        assertEquals("", request.getInputData());
    }

    @Test
    @DisplayName("Whitespace-only inputData passes validation and is preserved verbatim")
    void testWhitespaceInputDataPasses() {
        TestCaseRequest request = createValidRequest();
        String whitespaceInput = "   \t  \n  ";
        request.setInputData(whitespaceInput);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty(), "Expected whitespace inputData to pass validation, but found: " + violations);
        assertEquals(whitespaceInput, request.getInputData());
    }

    @Test
    @DisplayName("Missing (null) expectedOutput fails validation")
    void testMissingExpectedOutputFails() {
        TestCaseRequest request = createValidRequest();
        request.setExpectedOutput(null);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("expectedOutput") &&
                v.getMessage().contains("Expected output is required")
        ));
    }

    @Test
    @DisplayName("Blank expectedOutput fails validation")
    void testBlankExpectedOutputFails() {
        TestCaseRequest request = createValidRequest();
        request.setExpectedOutput("   \r\n  ");

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("expectedOutput") &&
                v.getMessage().contains("Expected output is required")
        ));
    }

    @Test
    @DisplayName("Missing (null) hidden value fails validation")
    void testMissingHiddenValueFails() {
        TestCaseRequest request = createValidRequest();
        request.setHidden(null);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("hidden") &&
                v.getMessage().contains("Hidden flag is required")
        ));
    }

    @Test
    @DisplayName("Negative sortOrder fails validation")
    void testNegativeSortOrderFails() {
        TestCaseRequest request = createValidRequest();
        request.setSortOrder(-1);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("sortOrder") &&
                v.getMessage().contains("greater than or equal to 0")
        ));
    }

    @Test
    @DisplayName("Zero sortOrder passes validation")
    void testZeroSortOrderPasses() {
        TestCaseRequest request = createValidRequest();
        request.setSortOrder(0);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
        assertEquals(0, request.getSortOrder());
    }

    @Test
    @DisplayName("Positive sortOrder passes validation")
    void testPositiveSortOrderPasses() {
        TestCaseRequest request = createValidRequest();
        request.setSortOrder(42);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
        assertEquals(42, request.getSortOrder());
    }

    @Test
    @DisplayName("Missing (null) sortOrder fails validation")
    void testMissingSortOrderFails() {
        TestCaseRequest request = createValidRequest();
        request.setSortOrder(null);

        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("sortOrder") &&
                v.getMessage().contains("Sort order is required")
        ));
    }

    @Test
    @DisplayName("Multiline input and expected output are preserved exactly without trimming")
    void testMultilineInputAndOutputPreserved() {
        String multilineInput = "5\n  10 20 30 40 50  \n\n6\n";
        String multilineOutput = "150\nCompleted with exit code 0\n";

        TestCaseRequest request = new TestCaseRequest(multilineInput, multilineOutput, true, 3);
        Set<ConstraintViolation<TestCaseRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
        // Verify whitespace and internal newlines are preserved verbatim
        assertEquals(multilineInput, request.getInputData());
        assertEquals(multilineOutput, request.getExpectedOutput());
        assertTrue(request.getInputData().startsWith("5\n  "));
        assertTrue(request.getInputData().endsWith("\n6\n"));
    }
}

