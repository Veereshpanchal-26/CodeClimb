package com.codearena.service;

import com.codearena.dto.ProblemRequest;
import com.codearena.dto.ProblemResponse;
import com.codearena.dto.SampleTestCaseResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.TestCase;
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
        assertEquals("Mathematics", results.getFirst().getTopic());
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
        assertEquals("Fundamentals", response.getTopic());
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
                "Dynamic Programming",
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
        assertEquals("Dynamic Programming", response.getTopic());
        assertEquals("Updated description.", response.getDescription());
        assertEquals(originalCreatedAt, response.getCreatedAt());

        verify(problemRepository).save(existing);
        assertEquals("Updated Problem Title", existing.getTitle());
        assertEquals(ProblemDifficulty.HARD, existing.getDifficulty());
        assertEquals("Dynamic Programming", existing.getTopic());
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

    @Test
    @DisplayName("createProblem canonicalizes topic casing and rejects unsupported topics")
    void createProblemValidatesAndCanonicalizesTopic() {
        ProblemRequest validLower = new ProblemRequest(
                "Valid Anagram",
                ProblemDifficulty.EASY,
                "strings",
                "Check if two strings are anagrams.",
                "Two lines",
                "true/false",
                "anagram\nnagaram",
                "true",
                "1 <= |s| <= 10^5"
        );
        when(problemRepository.existsByTitleIgnoreCase("Valid Anagram")).thenReturn(false);
        when(problemRepository.save(any(Problem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProblemResponse created = problemService.createProblem(validLower);
        assertEquals("Strings", created.getTopic());

        ProblemRequest invalidTopic = new ProblemRequest(
                "Mystery Problem",
                ProblemDifficulty.EASY,
                "UnsupportedTopic",
                "Desc",
                "In",
                "Out",
                "1",
                "1",
                "None"
        );
        when(problemRepository.existsByTitleIgnoreCase("Mystery Problem")).thenReturn(false);
        assertThrows(ValidationException.class, () -> problemService.createProblem(invalidTopic));
    }

    @Test
    @DisplayName("getSampleTestCases returns only visible test cases in sortOrder/id order without hidden field")
    void getSampleTestCasesReturnsVisibleOrderedSamples() {
        Problem existing = createProblem(11L, ProblemDifficulty.MEDIUM);
        TestCase first = new TestCase();
        first.setId(21L);
        first.setProblemId(11L);
        first.setSortOrder(1);
        first.setInputData("4\n2 7 11 15\n9");
        first.setExpectedOutput("0 1");
        first.setHidden(false);

        TestCase second = new TestCase();
        second.setId(22L);
        second.setProblemId(11L);
        second.setSortOrder(2);
        second.setInputData("3\n3 2 4\n6");
        second.setExpectedOutput("1 2");
        second.setHidden(false);

        when(problemRepository.findById(11L)).thenReturn(Optional.of(existing));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(first, second));

        List<SampleTestCaseResponse> samples = problemService.getSampleTestCases(11L);

        assertEquals(2, samples.size());
        assertEquals(21L, samples.get(0).getId());
        assertEquals(1, samples.get(0).getSortOrder());
        assertEquals("4\n2 7 11 15\n9", samples.get(0).getInputData());
        assertEquals("0 1", samples.get(0).getExpectedOutput());
        assertEquals(22L, samples.get(1).getId());
        assertEquals(2, samples.get(1).getSortOrder());
        verify(testCaseRepository).findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L);
    }

    @Test
    @DisplayName("getSampleTestCases returns empty list when problem exists with no visible test cases")
    void getSampleTestCasesReturnsEmptyListWhenNoneVisible() {
        Problem existing = createProblem(12L, ProblemDifficulty.EASY);
        when(problemRepository.findById(12L)).thenReturn(Optional.of(existing));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(12L))
                .thenReturn(List.of());

        List<SampleTestCaseResponse> samples = problemService.getSampleTestCases(12L);

        assertTrue(samples.isEmpty());
    }

    @Test
    @DisplayName("getSampleTestCases rejects invalid IDs and throws 404 exception when problem missing")
    void getSampleTestCasesValidatesAndThrowsWhenMissing() {
        assertThrows(ValidationException.class, () -> problemService.getSampleTestCases(0L));
        assertThrows(ValidationException.class, () -> problemService.getSampleTestCases(-5L));
        verifyNoInteractions(testCaseRepository);

        when(problemRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ProblemNotFoundException.class, () -> problemService.getSampleTestCases(999L));
        verifyNoInteractions(testCaseRepository);
    }

    @Test
    @DisplayName("SampleTestCaseResponse refuses to map a hidden test case")
    void sampleDtoRejectsHiddenTestCase() {
        TestCase hidden = new TestCase();
        hidden.setId(99L);
        hidden.setProblemId(11L);
        hidden.setSortOrder(3);
        hidden.setInputData("secret");
        hidden.setExpectedOutput("secret_out");
        hidden.setHidden(true);

        assertThrows(IllegalArgumentException.class, () -> SampleTestCaseResponse.fromEntity(hidden));
    }

    private Problem createProblem(Long id, ProblemDifficulty difficulty) {
        Problem problem = new Problem();
        problem.setId(id);
        problem.setTitle("Find a result");
        problem.setDescription("Find a result.");
        problem.setDifficulty(difficulty);
        problem.setTopic("Mathematics");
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
