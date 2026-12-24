package com.codearena.service;

import com.codearena.dto.ProblemRequest;
import com.codearena.dto.ProblemResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.exception.ConflictException;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.TestCaseRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProblemServiceTest {

    @Mock
    private ProblemRepository problemRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private TestCaseRepository testCaseRepository;

    @InjectMocks
    private ProblemService problemService;

    @Test
    @DisplayName("Returns all problems in repository order with complete response fields")
    void getAllProblemsMapsCompleteResponses() {
        Problem problem = createProblem(4L, ProblemDifficulty.MEDIUM);
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(problem));

        List<ProblemResponse> results = problemService.getAllProblems();

        assertEquals(1, results.size());
        assertEquals(4L, results.getFirst().getId());
        assertEquals("Medium", results.getFirst().getDifficulty());
        assertEquals("Read input", results.getFirst().getInputDescription());
        assertEquals("Return output", results.getFirst().getOutputDescription());
        assertEquals("2", results.getFirst().getSampleInput());
        assertEquals("4", results.getFirst().getSampleOutput());
        assertEquals("1 <= n <= 10", results.getFirst().getConstraints());
    }

    @Test
    @DisplayName("Returns complete details for an existing problem")
    void getProblemByIdReturnsProblem() {
        Problem problem = createProblem(4L, ProblemDifficulty.HARD);
        when(problemRepository.findById(4L)).thenReturn(Optional.of(problem));

        ProblemResponse response = problemService.getProblemById(4L);

        assertEquals("Hard", response.getDifficulty());
        assertEquals("Find a result.", response.getDescription());
    }

    @Test
    @DisplayName("Rejects zero and negative problem IDs without querying the repository")
    void getProblemByIdRejectsNonPositiveIds() {
        assertThrows(ValidationException.class, () -> problemService.getProblemById(0L));
        assertThrows(ValidationException.class, () -> problemService.getProblemById(-1L));
        verifyNoInteractions(problemRepository);
    }

    @Test
    @DisplayName("Throws a not-found exception for an unknown positive problem ID")
    void getProblemByIdThrowsWhenMissing() {
        when(problemRepository.findById(99L)).thenReturn(Optional.empty());

        ProblemNotFoundException error = assertThrows(
                ProblemNotFoundException.class,
                () -> problemService.getProblemById(99L)
        );

        assertEquals("Problem with ID 99 was not found.", error.getMessage());
    }

    @Test
    @DisplayName("createProblem successfully persists a problem and returns ProblemResponse")
    void createProblemSuccess() {
        ProblemRequest request = createProblemRequest("Two Sum", ProblemDifficulty.EASY);
        when(problemRepository.existsByTitleIgnoreCase("Two Sum")).thenReturn(false);
        when(problemRepository.save(any(Problem.class))).thenAnswer(invocation -> {
            Problem p = invocation.getArgument(0);
            assertNull(p.getId(), "Problem ID must be null before persistence");
            assertNull(p.getCreatedAt(), "createdAt must be null before persistence");
            p.setId(10L);
            p.setCreatedAt(LocalDateTime.of(2026, 3, 1, 10, 0));
            return p;
        });

        ProblemResponse response = problemService.createProblem(request);

        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("Two Sum", response.getTitle());
        assertEquals("Easy", response.getDifficulty());
        assertEquals("Description of Two Sum.", response.getDescription());
        assertEquals(LocalDateTime.of(2026, 3, 1, 10, 0), response.getCreatedAt());

        ArgumentCaptor<Problem> captor = ArgumentCaptor.forClass(Problem.class);
        verify(problemRepository).save(captor.capture());
        Problem saved = captor.getValue();
        assertEquals("Two Sum", saved.getTitle());
        assertEquals(ProblemDifficulty.EASY, saved.getDifficulty());
    }

    @Test
    @DisplayName("createProblem throws DuplicateResourceException when title already exists (case-insensitive)")
    void createProblemDuplicateTitleThrowsConflict() {
        ProblemRequest request = createProblemRequest("two sum", ProblemDifficulty.EASY);
        when(problemRepository.existsByTitleIgnoreCase("two sum")).thenReturn(true);

        DuplicateResourceException error = assertThrows(
                DuplicateResourceException.class,
                () -> problemService.createProblem(request)
        );

        assertTrue(error.getMessage().contains("already exists"));
        verify(problemRepository, never()).save(any());
    }

    @Test
    @DisplayName("createProblem rejects null request and blank title")
    void createProblemValidatesInput() {
        assertThrows(ValidationException.class, () -> problemService.createProblem(null));

        ProblemRequest blankTitleRequest = createProblemRequest("   ", ProblemDifficulty.EASY);
        assertThrows(ValidationException.class, () -> problemService.createProblem(blankTitleRequest));
        verify(problemRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateProblem successfully updates problem fields and preserves ID and createdAt")
    void updateProblemSuccess() {
        Problem existing = createProblem(5L, ProblemDifficulty.EASY);
        LocalDateTime originalCreatedAt = existing.getCreatedAt();

        ProblemRequest updateRequest = new ProblemRequest(
                "Updated Problem Title",
                ProblemDifficulty.HARD,
                "Updated description.",
                "New input description.",
                "New output description.",
                "10",
                "20",
                "N <= 100"
        );

        when(problemRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(problemRepository.existsByTitleIgnoreCaseAndIdNot("Updated Problem Title", 5L)).thenReturn(false);
        when(problemRepository.save(any(Problem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProblemResponse response = problemService.updateProblem(5L, updateRequest);

        assertEquals(5L, response.getId());
        assertEquals("Updated Problem Title", response.getTitle());
        assertEquals("Hard", response.getDifficulty());
        assertEquals("Updated description.", response.getDescription());
        assertEquals(originalCreatedAt, response.getCreatedAt());

        verify(problemRepository).save(existing);
        assertEquals("Updated Problem Title", existing.getTitle());
        assertEquals(ProblemDifficulty.HARD, existing.getDifficulty());
    }

    @Test
    @DisplayName("updateProblem succeeds when retaining the same title")
    void updateProblemRetainingSameTitleSuccess() {
        Problem existing = createProblem(5L, ProblemDifficulty.EASY);
        existing.setTitle("Existing Title");

        ProblemRequest updateRequest = createProblemRequest("Existing Title", ProblemDifficulty.MEDIUM);

        when(problemRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(problemRepository.existsByTitleIgnoreCaseAndIdNot("Existing Title", 5L)).thenReturn(false);
        when(problemRepository.save(any(Problem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProblemResponse response = problemService.updateProblem(5L, updateRequest);

        assertEquals("Existing Title", response.getTitle());
        assertEquals("Medium", response.getDifficulty());
        verify(problemRepository).save(existing);
    }

    @Test
    @DisplayName("updateProblem throws DuplicateResourceException when new title conflicts with another problem")
    void updateProblemDuplicateTitleThrowsConflict() {
        Problem existing = createProblem(5L, ProblemDifficulty.EASY);
        ProblemRequest updateRequest = createProblemRequest("Already Taken Title", ProblemDifficulty.MEDIUM);

        when(problemRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(problemRepository.existsByTitleIgnoreCaseAndIdNot("Already Taken Title", 5L)).thenReturn(true);

        DuplicateResourceException error = assertThrows(
                DuplicateResourceException.class,
                () -> problemService.updateProblem(5L, updateRequest)
        );

        assertTrue(error.getMessage().contains("already exists"));
        verify(problemRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateProblem throws ProblemNotFoundException for nonexistent problem ID")
    void updateProblemNonexistentThrowsNotFound() {
        ProblemRequest updateRequest = createProblemRequest("Any Title", ProblemDifficulty.MEDIUM);
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ProblemNotFoundException.class,
                () -> problemService.updateProblem(999L, updateRequest)
        );
        verify(problemRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateProblem validates ID and request payload")
    void updateProblemValidatesIdAndPayload() {
        ProblemRequest request = createProblemRequest("Title", ProblemDifficulty.EASY);
        assertThrows(ValidationException.class, () -> problemService.updateProblem(0L, request));
        assertThrows(ValidationException.class, () -> problemService.updateProblem(-1L, request));
        assertThrows(ValidationException.class, () -> problemService.updateProblem(1L, null));
    }

    @Test
    @DisplayName("deleteProblem deletes problem and associated test cases when no submissions exist")
    void deleteProblemSuccessWithoutSubmissions() {
        Problem existing = createProblem(3L, ProblemDifficulty.EASY);
        when(problemRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(submissionRepository.countByProblemId(3L)).thenReturn(0L);

        problemService.deleteProblem(3L);

        verify(testCaseRepository).deleteAllByProblemId(3L);
        verify(problemRepository).delete(existing);
    }

    @Test
    @DisplayName("deleteProblem throws ConflictException when historical submissions exist")
    void deleteProblemBlockedWhenSubmissionsExist() {
        Problem existing = createProblem(2L, ProblemDifficulty.EASY);
        existing.setTitle("Add Two Numbers");
        when(problemRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(submissionRepository.countByProblemId(2L)).thenReturn(5L);

        ConflictException error = assertThrows(
                ConflictException.class,
                () -> problemService.deleteProblem(2L)
        );

        assertTrue(error.getMessage().contains("5 student submission(s) reference it"));
        assertTrue(error.getMessage().contains("Deletion is blocked"));
        verify(testCaseRepository, never()).deleteAllByProblemId(anyLong());
        verify(problemRepository, never()).delete(any());
    }

    @Test
    @DisplayName("deleteProblem throws ProblemNotFoundException for unknown ID")
    void deleteProblemNonexistentThrowsNotFound() {
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ProblemNotFoundException.class,
                () -> problemService.deleteProblem(999L)
        );
        verifyNoInteractions(submissionRepository);
        verifyNoInteractions(testCaseRepository);
    }

    @Test
    @DisplayName("deleteProblem validates ID parameter")
    void deleteProblemValidatesId() {
        assertThrows(ValidationException.class, () -> problemService.deleteProblem(0L));
        assertThrows(ValidationException.class, () -> problemService.deleteProblem(-2L));
        assertThrows(ValidationException.class, () -> problemService.deleteProblem(null));
    }

    private Problem createProblem(Long id, ProblemDifficulty difficulty) {
        Problem problem = new Problem();
        problem.setId(id);
        problem.setTitle("Find a result");
        problem.setDescription("Find a result.");
        problem.setDifficulty(difficulty);
        problem.setInputDescription("Read input");
        problem.setOutputDescription("Return output");
        problem.setSampleInput("2");
        problem.setSampleOutput("4");
        problem.setConstraints("1 <= n <= 10");
        problem.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0));
        return problem;
    }

    private ProblemRequest createProblemRequest(String title, ProblemDifficulty difficulty) {
        return new ProblemRequest(
                title,
                difficulty,
                "Description of " + title + ".",
                "Input description.",
                "Output description.",
                "1 2",
                "3",
                "1 <= N <= 100"
        );
    }
}
