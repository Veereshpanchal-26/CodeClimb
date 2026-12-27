package com.codearena.dto;

import com.codearena.entity.ProblemDifficulty;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * ProblemRequest Validation Tests
 * 
 * Verifies Bean Validation rules, maximum-length constraints, whitespace trimming,
 * and JSON deserialization handling for the ProblemRequest DTO.
 */
class ProblemRequestTest {

    private Validator validator;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
        objectMapper = new ObjectMapper();
    }

    private ProblemRequest createValidRequest() {
        return new ProblemRequest(
                "Valid Problem Title",
                ProblemDifficulty.EASY,
                "A clear problem description.",
                "First line contains integer N.",
                "Output the result integer.",
                "4\n1 2 3 4",
                "10",
                "1 <= N <= 10^5"
        );
    }

    @Test
    @DisplayName("Valid ProblemRequest passes all bean validation constraints")
    void testValidRequestPasses() {
        ProblemRequest request = createValidRequest();
        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty(), "Expected no violations for a valid request, but found: " + violations);
    }

    @Test
    @DisplayName("Blank or null title fails validation")
    void testBlankTitleFails() {
        ProblemRequest request = createValidRequest();

        request.setTitle("");
        Set<ConstraintViolation<ProblemRequest>> violationsEmpty = validator.validate(request);
        assertFalse(violationsEmpty.isEmpty());
        assertTrue(violationsEmpty.stream().anyMatch(v -> v.getPropertyPath().toString().equals("title")));

        request.setTitle("   ");
        Set<ConstraintViolation<ProblemRequest>> violationsWhitespace = validator.validate(request);
        assertFalse(violationsWhitespace.isEmpty());
        assertTrue(violationsWhitespace.stream().anyMatch(v -> v.getPropertyPath().toString().equals("title")));

        request.setTitle(null);
        Set<ConstraintViolation<ProblemRequest>> violationsNull = validator.validate(request);
        assertFalse(violationsNull.isEmpty());
        assertTrue(violationsNull.stream().anyMatch(v -> v.getPropertyPath().toString().equals("title")));
    }

    @Test
    @DisplayName("Title exceeding 200 characters fails validation")
    void testTitleTooLongFails() {
        ProblemRequest request = createValidRequest();
        String longTitle = "A".repeat(201);
        request.setTitle(longTitle);

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> 
                v.getPropertyPath().toString().equals("title") && 
                v.getMessage().contains("200 characters")
        ));
    }

    @Test
    @DisplayName("Title of exactly 200 characters passes validation")
    void testTitleExactly200Passes() {
        ProblemRequest request = createValidRequest();
        String maxTitle = "A".repeat(200);
        request.setTitle(maxTitle);

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertTrue(violations.isEmpty());
        assertEquals(200, request.getTitle().length());
    }

    @Test
    @DisplayName("Blank, null, or oversized topic fails validation")
    void testInvalidTopicFails() {
        ProblemRequest request = createValidRequest();

        request.setTopic("");
        assertTrue(validator.validate(request).stream().anyMatch(v -> v.getPropertyPath().toString().equals("topic")));

        request.setTopic("   ");
        assertTrue(validator.validate(request).stream().anyMatch(v -> v.getPropertyPath().toString().equals("topic")));

        request.setTopic(null);
        assertTrue(validator.validate(request).stream().anyMatch(v -> v.getPropertyPath().toString().equals("topic")));

        request.setTopic("T".repeat(51));
        assertTrue(validator.validate(request).stream().anyMatch(v ->
                v.getPropertyPath().toString().equals("topic") && v.getMessage().contains("50 characters")));
    }

    @Test
    @DisplayName("Topic trims surrounding whitespace and defaults safely in 8-arg constructor")
    void testTopicTrimmingAndDefaultCompatibility() {
        ProblemRequest request = new ProblemRequest();
        request.setTopic("  Arrays  ");
        assertEquals("Arrays", request.getTopic());

        ProblemRequest legacy = createValidRequest();
        assertEquals("Fundamentals", legacy.getTopic());
    }

    @Test
    @DisplayName("Blank description fails validation")
    void testBlankDescriptionFails() {
        ProblemRequest request = createValidRequest();
        request.setDescription("   ");

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("description")));
    }

    @Test
    @DisplayName("Missing (null) difficulty fails validation")
    void testMissingDifficultyFails() {
        ProblemRequest request = createValidRequest();
        request.setDifficulty(null);

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("difficulty")));
    }

    @Test
    @DisplayName("Blank input/output descriptions fail validation")
    void testBlankInputAndOutputDescriptionFails() {
        ProblemRequest request = createValidRequest();
        request.setInputDescription("");
        request.setOutputDescription("");

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertEquals(2, violations.size());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("inputDescription")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("outputDescription")));
    }

    @Test
    @DisplayName("Blank sample input/output fails validation")
    void testBlankSampleInputOutputFails() {
        ProblemRequest request = createValidRequest();
        request.setSampleInput("");
        request.setSampleOutput("");

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertEquals(2, violations.size());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("sampleInput")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("sampleOutput")));
    }

    @Test
    @DisplayName("Blank constraints fail validation")
    void testBlankConstraintsFails() {
        ProblemRequest request = createValidRequest();
        request.setConstraints("   ");

        Set<ConstraintViolation<ProblemRequest>> violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("constraints")));
    }

    @Test
    @DisplayName("Invalid difficulty in JSON payload fails deserialization")
    void testInvalidDifficultyJsonThrowsException() {
        String json = """
            {
                "title": "Problem With Invalid Difficulty",
                "difficulty": "EXTREME",
                "description": "Description",
                "inputDescription": "Input",
                "outputDescription": "Output",
                "sampleInput": "1",
                "sampleOutput": "1",
                "constraints": "none"
            }
            """;

        assertThrows(Exception.class, () -> objectMapper.readValue(json, ProblemRequest.class));
    }

    @Test
    @DisplayName("Valid case-insensitive difficulty in JSON payload deserializes successfully")
    void testCaseInsensitiveDifficultyJsonDeserializes() throws Exception {
        String jsonEasy = """
            {
                "title": "Easy Problem",
                "difficulty": "easy",
                "description": "Description",
                "inputDescription": "Input",
                "outputDescription": "Output",
                "sampleInput": "1",
                "sampleOutput": "1",
                "constraints": "none"
            }
            """;

        ProblemRequest requestEasy = objectMapper.readValue(jsonEasy, ProblemRequest.class);
        assertEquals(ProblemDifficulty.EASY, requestEasy.getDifficulty());

        String jsonMedium = """
            {
                "title": "Medium Problem",
                "difficulty": "Medium",
                "description": "Description",
                "inputDescription": "Input",
                "outputDescription": "Output",
                "sampleInput": "1",
                "sampleOutput": "1",
                "constraints": "none"
            }
            """;

        ProblemRequest requestMedium = objectMapper.readValue(jsonMedium, ProblemRequest.class);
        assertEquals(ProblemDifficulty.MEDIUM, requestMedium.getDifficulty());
    }

    @Test
    @DisplayName("Text inputs trim surrounding whitespace automatically")
    void testWhitespaceTrimming() {
        ProblemRequest request = new ProblemRequest();
        request.setTitle("   Padded Title   ");
        request.setDescription("   Padded Description   ");
        request.setInputDescription("   Padded Input   ");
        request.setOutputDescription("   Padded Output   ");
        request.setSampleInput("   1 2 3   ");
        request.setSampleOutput("   6   ");
        request.setConstraints("   N <= 10   ");

        assertEquals("Padded Title", request.getTitle());
        assertEquals("Padded Description", request.getDescription());
        assertEquals("Padded Input", request.getInputDescription());
        assertEquals("Padded Output", request.getOutputDescription());
        assertEquals("1 2 3", request.getSampleInput());
        assertEquals("6", request.getSampleOutput());
        assertEquals("N <= 10", request.getConstraints());
    }
}

