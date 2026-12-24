package com.codearena.service;

import com.codearena.dto.TestCaseRequest;
import com.codearena.dto.TestCaseResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.TestCase;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.TestCaseNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.TestCaseRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * TestCaseService
 * 
 * Provides business logic for managing problem test cases:
 * - Listing all test cases for a problem (both sample and hidden).
 * - Retrieving individual test cases with problem ownership verification.
 * - Creating new test cases associated with a verified problem.
 * - Updating existing test case inputs, outputs, visibility, and sort order.
 * - Safely deleting test cases without cascading to parent problems or student submissions.
 */
@Service
public class TestCaseService {

    private final TestCaseRepository testCaseRepository;
    private final ProblemRepository problemRepository;

    public TestCaseService(TestCaseRepository testCaseRepository, ProblemRepository problemRepository) {
        this.testCaseRepository = testCaseRepository;
        this.problemRepository = problemRepository;
    }

    /**
     * Retrieves all test cases configured for a specific problem.
     * Returns both sample and hidden test cases ordered by sortOrder ascending, then id ascending.
     *
     * @param problemId ID of the problem
     * @return List of TestCaseResponse DTOs
     */
    @Transactional(readOnly = true)
    public List<TestCaseResponse> getTestCasesByProblemId(Long problemId) {
        requireProblem(problemId);
        return testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId).stream()
                .map(TestCaseResponse::fromEntity)
                .toList();
    }

    /**
     * Retrieves a specific test case by ID and problem ID.
     * Throws TestCaseNotFoundException if the test case does not exist or belongs to another problem.
     *
     * @param problemId ID of the owning problem
     * @param testCaseId ID of the test case
     * @return TestCaseResponse DTO
     */
    @Transactional(readOnly = true)
    public TestCaseResponse getTestCaseById(Long problemId, Long testCaseId) {
        TestCase testCase = requireTestCase(problemId, testCaseId);
        return TestCaseResponse.fromEntity(testCase);
    }

    /**
     * Creates a new test case for a verified problem.
     * Problem ID is assigned strictly from the method argument, never from request payload.
     * Multiline input and output are preserved verbatim.
     *
     * @param problemId ID of the owning problem
     * @param request Validated TestCaseRequest DTO
     * @return TestCaseResponse representing the persisted test case
     */
    @Transactional
    public TestCaseResponse createTestCase(Long problemId, TestCaseRequest request) {
        requireProblem(problemId);
        if (request == null) {
            throw new ValidationException("Test case request cannot be null.");
        }

        TestCase testCase = new TestCase();
        testCase.setProblemId(problemId);
        testCase.setInputData(request.getInputData());
        testCase.setExpectedOutput(request.getExpectedOutput());
        testCase.setHidden(Boolean.TRUE.equals(request.getHidden()));
        testCase.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);

        TestCase saved = testCaseRepository.save(testCase);
        return TestCaseResponse.fromEntity(saved);
    }

    /**
     * Updates an existing test case.
     * Verifies problem existence and ownership.
     * Modifies only inputData, expectedOutput, hidden, and sortOrder.
     * Preserves ID, problem relationship, and createdAt timestamp.
     *
     * @param problemId ID of the owning problem
     * @param testCaseId ID of the test case to update
     * @param request Validated TestCaseRequest DTO
     * @return Updated TestCaseResponse DTO
     */
    @Transactional
    public TestCaseResponse updateTestCase(Long problemId, Long testCaseId, TestCaseRequest request) {
        TestCase testCase = requireTestCase(problemId, testCaseId);
        if (request == null) {
            throw new ValidationException("Test case request cannot be null.");
        }

        testCase.setInputData(request.getInputData());
        testCase.setExpectedOutput(request.getExpectedOutput());
        testCase.setHidden(Boolean.TRUE.equals(request.getHidden()));
        testCase.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);

        TestCase updated = testCaseRepository.save(testCase);
        return TestCaseResponse.fromEntity(updated);
    }

    /**
     * Deletes a specific test case belonging to a problem.
     * Deletes only that single test case. Never deletes the parent problem or student submissions.
     *
     * @param problemId ID of the owning problem
     * @param testCaseId ID of the test case to delete
     */
    @Transactional
    public void deleteTestCase(Long problemId, Long testCaseId) {
        TestCase testCase = requireTestCase(problemId, testCaseId);
        testCaseRepository.delete(testCase);
    }

    private Problem requireProblem(Long problemId) {
        if (problemId == null || problemId <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
        return problemRepository.findById(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));
    }

    private void validateTestCaseId(Long testCaseId) {
        if (testCaseId == null || testCaseId <= 0) {
            throw new ValidationException("Test case ID must be a positive integer.");
        }
    }

    private TestCase requireTestCase(Long problemId, Long testCaseId) {
        validateTestCaseId(testCaseId);
        requireProblem(problemId);
        return testCaseRepository.findByIdAndProblemId(testCaseId, problemId)
                .orElseThrow(() -> new TestCaseNotFoundException(testCaseId, problemId));
    }
}
