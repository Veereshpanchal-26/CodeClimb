package com.codearena.controller;

import com.codearena.dto.ProblemRequest;
import com.codearena.dto.ProblemResponse;
import com.codearena.service.ProblemService;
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
 * AdminProblemController
 * 
 * Provides administrative REST API endpoints for full problem lifecycle management:
 * - Listing all problems
 * - Fetching problem details by ID
 * - Creating new problems with validation
 * - Updating existing problem specifications
 * - Safe referential-integrity deletion
 * 
 * All endpoints are secured by Spring Security filter chain rule hasRole('ADMIN')
 * and method-level @PreAuthorize("hasRole('ADMIN')").
 */
@RestController
@RequestMapping("/api/admin/problems")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProblemController {

    private final ProblemService problemService;

    public AdminProblemController(ProblemService problemService) {
        this.problemService = problemService;
    }

    /**
     * Lists all problems for administrative overview and management.
     * 
     * @return HTTP 200 OK with list of all ProblemResponses
     */
    @GetMapping
    public ResponseEntity<List<ProblemResponse>> getAllProblems() {
        return ResponseEntity.ok(problemService.getAllProblems());
    }

    /**
     * Retrieves an individual problem by ID for admin inspection or edit pre-fill.
     * 
     * @param id Problem ID
     * @return HTTP 200 OK with ProblemResponse
     */
    @GetMapping("/{id}")
    public ResponseEntity<ProblemResponse> getProblemById(@PathVariable Long id) {
        return ResponseEntity.ok(problemService.getProblemById(id));
    }

    /**
     * Creates a new coding problem.
     * 
     * @param request Validated ProblemRequest payload
     * @return HTTP 201 Created with ProblemResponse and Location header pointing to /api/problems/{id}
     */
    @PostMapping
    public ResponseEntity<ProblemResponse> createProblem(@Valid @RequestBody ProblemRequest request) {
        ProblemResponse response = problemService.createProblem(request);
        URI location = URI.create("/api/problems/" + response.getId());
        return ResponseEntity.created(location).body(response);
    }

    /**
     * Updates an existing coding problem.
     * 
     * @param id Problem ID to update
     * @param request Validated ProblemRequest payload
     * @return HTTP 200 OK with updated ProblemResponse
     */
    @PutMapping("/{id}")
    public ResponseEntity<ProblemResponse> updateProblem(
            @PathVariable Long id,
            @Valid @RequestBody ProblemRequest request
    ) {
        ProblemResponse response = problemService.updateProblem(id, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Deletes a coding problem safely.
     * Blocked with HTTP 409 Conflict if historical student submissions exist.
     * Cleans up associated test cases and entity if eligible.
     * 
     * @param id Problem ID to delete
     * @return HTTP 204 No Content
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProblem(@PathVariable Long id) {
        problemService.deleteProblem(id);
        return ResponseEntity.noContent().build();
    }
}

