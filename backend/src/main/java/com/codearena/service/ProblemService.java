package com.codearena.service;

import com.codearena.dto.ProblemRequest;
import com.codearena.dto.ProblemResponse;
import com.codearena.entity.Problem;
import com.codearena.exception.ConflictException;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.TestCaseRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ProblemService
 * 
 * Provides business logic for problem discovery, retrieval, creation, modification,
 * and safe referential-integrity deletion.
 */
@Service
public class ProblemService {

    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;
    private final TestCaseRepository testCaseRepository;

    public ProblemService(
            ProblemRepository problemRepository,
            SubmissionRepository submissionRepository,
            TestCaseRepository testCaseRepository
    ) {
        this.problemRepository = problemRepository;
        this.submissionRepository = submissionRepository;
        this.testCaseRepository = testCaseRepository;
    }

    @Transactional(readOnly = true)
    public List<ProblemResponse> getAllProblems() {
        return problemRepository.findAllByOrderByIdAsc().stream()
                .map(ProblemResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProblemResponse getProblemById(Long id) {
        if (id == null || id <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
        Problem problem = problemRepository.findById(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));
        return ProblemResponse.fromEntity(problem);
    }

    /**
     * Creates a new problem from a validated request payload.
     * Enforces case-insensitive title uniqueness.
     * Never accepts or overwrites auto-generated ID or creation timestamp.
     *
     * @param request Validated ProblemRequest DTO
     * @return ProblemResponse representing the persisted problem
     */
    @Transactional
    public ProblemResponse createProblem(ProblemRequest request) {
        if (request == null) {
            throw new ValidationException("Problem request cannot be null.");
        }

        String trimmedTitle = (request.getTitle() != null) ? request.getTitle().trim() : "";
        if (trimmedTitle.isEmpty()) {
            throw new ValidationException("Problem title is required.");
        }

        if (problemRepository.existsByTitleIgnoreCase(trimmedTitle)) {
            throw new DuplicateResourceException("A problem with the title '" + trimmedTitle + "' already exists.");
        }

        Problem problem = new Problem();
        problem.setTitle(trimmedTitle);
        problem.setDifficulty(request.getDifficulty());
        problem.setDescription(request.getDescription());
        problem.setInputDescription(request.getInputDescription());
        problem.setOutputDescription(request.getOutputDescription());
        problem.setSampleInput(request.getSampleInput());
        problem.setSampleOutput(request.getSampleOutput());
        problem.setConstraints(request.getConstraints());

        Problem savedProblem = problemRepository.save(problem);
        return ProblemResponse.fromEntity(savedProblem);
    }

    /**
     * Updates an existing problem.
     * Enforces that the problem exists and that the updated title does not conflict
     * with any other problem (case-insensitive), while allowing the problem to retain its own title.
     * Preserves existing ID and creation timestamp.
     *
     * @param id Problem ID to update
     * @param request Validated ProblemRequest DTO
     * @return Updated ProblemResponse
     */
    @Transactional
    public ProblemResponse updateProblem(Long id, ProblemRequest request) {
        if (id == null || id <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
        if (request == null) {
            throw new ValidationException("Problem request cannot be null.");
        }

        Problem problem = problemRepository.findById(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));

        String trimmedTitle = (request.getTitle() != null) ? request.getTitle().trim() : "";
        if (trimmedTitle.isEmpty()) {
            throw new ValidationException("Problem title is required.");
        }

        if (problemRepository.existsByTitleIgnoreCaseAndIdNot(trimmedTitle, id)) {
            throw new DuplicateResourceException("A problem with the title '" + trimmedTitle + "' already exists.");
        }

        problem.setTitle(trimmedTitle);
        problem.setDifficulty(request.getDifficulty());
        problem.setDescription(request.getDescription());
        problem.setInputDescription(request.getInputDescription());
        problem.setOutputDescription(request.getOutputDescription());
        problem.setSampleInput(request.getSampleInput());
        problem.setSampleOutput(request.getSampleOutput());
        problem.setConstraints(request.getConstraints());

        Problem updatedProblem = problemRepository.save(problem);
        return ProblemResponse.fromEntity(updatedProblem);
    }

    /**
     * Safely deletes a problem if no student submissions reference it.
     * If historical submissions exist, deletion is blocked with a ConflictException to protect student data.
     * If no submissions exist, associated test cases are deleted within the transaction before deleting the problem.
     *
     * @param id Problem ID to delete
     */
    @Transactional
    public void deleteProblem(Long id) {
        if (id == null || id <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }

        Problem problem = problemRepository.findById(id)
                .orElseThrow(() -> new ProblemNotFoundException(id));

        long submissionCount = submissionRepository.countByProblemId(id);
        if (submissionCount > 0) {
            throw new ConflictException("Cannot delete problem '" + problem.getTitle() + "' (ID: " + id
                    + ") because " + submissionCount + " student submission(s) reference it. Deletion is blocked to preserve student history.");
        }

        // Safe cleanup: delete associated test cases first, then delete the problem entity
        testCaseRepository.deleteAllByProblemId(id);
        problemRepository.delete(problem);
    }
}
