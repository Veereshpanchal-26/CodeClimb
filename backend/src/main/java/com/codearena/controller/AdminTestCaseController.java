package com.codearena.controller;

import com.codearena.dto.TestCaseRequest;
import com.codearena.dto.TestCaseResponse;
import com.codearena.service.TestCaseService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AdminTestCaseController
 * 
 * Provides administrative REST API endpoints for problem-scoped test case management:
 * - Listing all test cases for a problem (both sample and hidden)
 * - Retrieving a specific test case by ID and problem ID
 * - Creating a new test case for a problem
 * - Updating an existing test case
 * - Deleting a test case safely
 * 
 * Secured by Spring Security filter chain rule hasRole('ADMIN')
 * and method-level @PreAuthorize("hasRole('ADMIN')").
 */
@RestController
@RequestMapping("/api/admin/problems/{problemId}/test-cases")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTestCaseController {

    private final TestCaseService testCaseService;

    public AdminTestCaseController(TestCaseService testCaseService) {
        this.testCaseService = testCaseService;
    }

    /**
     * Lists all test cases for the specified problem.
     * Returns both sample and hidden test cases.
     * 
     * @param problemId ID of the problem
     * @return HTTP 200 OK with list of TestCaseResponse objects
     */
    @GetMapping
    public ResponseEntity<List<TestCaseResponse>> getTestCasesByProblemId(@PathVariable Long problemId) {
        return ResponseEntity.ok(testCaseService.getTestCasesByProblemId(problemId));
    }

    /**
     * Retrieves a specific test case by ID and problem ID.
     * 
     * @param problemId ID of the problem
     * @param testCaseId ID of the test case
     * @return HTTP 200 OK with TestCaseResponse
     */
    @GetMapping("/{testCaseId}")
    public ResponseEntity<TestCaseResponse> getTestCaseById(
            @PathVariable Long problemId,
            @PathVariable Long testCaseId
    ) {
        return ResponseEntity.ok(testCaseService.getTestCaseById(problemId, testCaseId));
    }

    /**
     * Creates a new test case for the specified problem.
     * 
     * @param problemId ID of the problem
     * @param request Validated TestCaseRequest payload
     * @return HTTP 201 Created with TestCaseResponse and Location header
     */
    @PostMapping
    public ResponseEntity<TestCaseResponse> createTestCase(
            @PathVariable Long problemId,
            @Valid @RequestBody TestCaseRequest request
    ) {
        TestCaseResponse response = testCaseService.createTestCase(problemId, request);
        URI location = URI.create(String.format("/api/admin/problems/%d/test-cases/%d", problemId, response.getId()));
        return ResponseEntity.created(location).body(response);
    }

    /**
     * Updates an existing test case.
     * 
     * @param problemId ID of the problem
     * @param testCaseId ID of the test case to update
     * @param request Validated TestCaseRequest payload
     * @return HTTP 200 OK with updated TestCaseResponse
     */
    @PutMapping("/{testCaseId}")
    public ResponseEntity<TestCaseResponse> updateTestCase(
            @PathVariable Long problemId,
            @PathVariable Long testCaseId,
            @Valid @RequestBody TestCaseRequest request
    ) {
        TestCaseResponse response = testCaseService.updateTestCase(problemId, testCaseId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Deletes a test case safely.
     * 
     * @param problemId ID of the problem
     * @param testCaseId ID of the test case to delete
     * @return HTTP 204 No Content
     */
    @DeleteMapping("/{testCaseId}")
    public ResponseEntity<Void> deleteTestCase(
            @PathVariable Long problemId,
            @PathVariable Long testCaseId
    ) {
        testCaseService.deleteTestCase(problemId, testCaseId);
        return ResponseEntity.noContent().build();
    }
}

