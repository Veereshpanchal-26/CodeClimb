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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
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
class TestCaseServiceTest {

    @Mock
    private TestCaseRepository testCaseRepository;

    @Mock
    private ProblemRepository problemRepository;

    @InjectMocks
    private TestCaseService testCaseService;

    private Problem existingProblem;

    @BeforeEach
    void setUp() {
        existingProblem = new Problem();
        existingProblem.setId(10L);
        existingProblem.setTitle("Sample Challenge");
    }

    private TestCase createTestCase(Long id, Long problemId, String input, String output, boolean hidden, int sortOrder) {
        TestCase tc = new TestCase();
        tc.setId(id);
        tc.setProblemId(problemId);
        tc.setInputData(input);
        tc.setExpectedOutput(output);
        tc.setHidden(hidden);
        tc.setSortOrder(sortOrder);
        tc.setCreatedAt(LocalDateTime.of(2026, 11, 15, 10, 0));
        return tc;
    }

    @Test
    @DisplayName("1. Get all test cases for an existing problem successfully")
    void testGetAllTestCasesForExistingProblem() {
        TestCase tc1 = createTestCase(1L, 10L, "3 5", "8", false, 1);
        TestCase tc2 = createTestCase(2L, 10L, "10 20", "30", true, 2);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(10L)).thenReturn(List.of(tc1, tc2));

        List<TestCaseResponse> responses = testCaseService.getTestCasesByProblemId(10L);

        assertEquals(2, responses.size());
        assertEquals(1L, responses.get(0).getId());
        assertEquals("3 5", responses.get(0).getInputData());
        assertEquals(2L, responses.get(1).getId());
        assertEquals("10 20", responses.get(1).getInputData());
    }

    @Test
    @DisplayName("2. Get test cases returned in correct sort order")
    void testGetTestCasesReturnedInCorrectSortOrder() {
        TestCase tcLowOrder = createTestCase(101L, 10L, "first", "out1", false, 0);
        TestCase tcHighOrder = createTestCase(102L, 10L, "second", "out2", true, 5);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(10L))
                .thenReturn(List.of(tcLowOrder, tcHighOrder));

        List<TestCaseResponse> responses = testCaseService.getTestCasesByProblemId(10L);

        assertEquals(0, responses.get(0).getSortOrder());
        assertEquals(5, responses.get(1).getSortOrder());
        assertEquals(101L, responses.get(0).getId());
        assertEquals(102L, responses.get(1).getId());
    }

    @Test
    @DisplayName("3. Get test cases throws ProblemNotFoundException when problem does not exist")
    void testGetTestCasesProblemDoesNotExist() {
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ProblemNotFoundException.class, () -> testCaseService.getTestCasesByProblemId(999L));
        verify(testCaseRepository, never()).findAllByProblemIdOrderBySortOrderAscIdAsc(any());
    }

    @Test
    @DisplayName("4. Get a specific test case successfully")
    void testGetSpecificTestCase() {
        TestCase tc = createTestCase(5L, 10L, "2 4", "6", false, 1);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.of(tc));

        TestCaseResponse response = testCaseService.getTestCaseById(10L, 5L);

        assertNotNull(response);
        assertEquals(5L, response.getId());
        assertEquals(10L, response.getProblemId());
        assertEquals("2 4", response.getInputData());
        assertEquals("6", response.getExpectedOutput());
        assertFalse(response.isHidden());
    }

    @Test
    @DisplayName("5. Get specific test case throws TestCaseNotFoundException when test case does not exist")
    void testGetSpecificTestCaseDoesNotExist() {
        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(99L, 10L)).thenReturn(Optional.empty());

        assertThrows(TestCaseNotFoundException.class, () -> testCaseService.getTestCaseById(10L, 99L));
    }

    @Test
    @DisplayName("6. Get specific test case throws TestCaseNotFoundException when test case belongs to another problem")
    void testGetSpecificTestCaseBelongsToAnotherProblem() {
        // findByIdAndProblemId returns empty because problemId does not match
        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.empty());

        assertThrows(TestCaseNotFoundException.class, () -> testCaseService.getTestCaseById(10L, 5L));
    }

    @Test
    @DisplayName("7. Create a test case successfully")
    void testCreateTestCaseSuccessfully() {
        TestCaseRequest request = new TestCaseRequest("7 3", "10", false, 2);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.save(any(TestCase.class))).thenAnswer(invocation -> {
            TestCase tc = invocation.getArgument(0);
            tc.setId(50L);
            tc.setCreatedAt(LocalDateTime.now());
            return tc;
        });

        TestCaseResponse response = testCaseService.createTestCase(10L, request);

        assertNotNull(response);
        assertEquals(50L, response.getId());
        assertEquals(10L, response.getProblemId());
        assertEquals("7 3", response.getInputData());
        assertEquals("10", response.getExpectedOutput());
        assertFalse(response.isHidden());
        assertEquals(2, response.getSortOrder());

        ArgumentCaptor<TestCase> captor = ArgumentCaptor.forClass(TestCase.class);
        verify(testCaseRepository).save(captor.capture());
        assertEquals(10L, captor.getValue().getProblemId());
        assertEquals("7 3", captor.getValue().getInputData());
    }

    @Test
    @DisplayName("8. Create test case throws ProblemNotFoundException when problem does not exist")
    void testCreateTestCaseWithNonexistentProblem() {
        TestCaseRequest request = new TestCaseRequest("7 3", "10", false, 0);
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ProblemNotFoundException.class, () -> testCaseService.createTestCase(999L, request));
        verify(testCaseRepository, never()).save(any());
    }

    @Test
    @DisplayName("9. Update a test case successfully")
    void testUpdateTestCaseSuccessfully() {
        TestCase existingTc = createTestCase(5L, 10L, "old in", "old out", false, 1);
        TestCaseRequest updateRequest = new TestCaseRequest("new in", "new out", true, 8);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.of(existingTc));
        when(testCaseRepository.save(any(TestCase.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TestCaseResponse response = testCaseService.updateTestCase(10L, 5L, updateRequest);

        assertEquals(5L, response.getId());
        assertEquals(10L, response.getProblemId());
        assertEquals("new in", response.getInputData());
        assertEquals("new out", response.getExpectedOutput());
        assertTrue(response.isHidden());
        assertEquals(8, response.getSortOrder());
    }

    @Test
    @DisplayName("10. Update preserves ID, problemId, and createdAt")
    void testUpdatePreservesIdAndCreatedAt() {
        LocalDateTime originalCreatedAt = LocalDateTime.of(2026, 1, 1, 12, 0);
        TestCase existingTc = createTestCase(5L, 10L, "in", "out", false, 1);
        existingTc.setCreatedAt(originalCreatedAt);

        TestCaseRequest updateRequest = new TestCaseRequest("updated in", "updated out", true, 3);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.of(existingTc));
        when(testCaseRepository.save(any(TestCase.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TestCaseResponse response = testCaseService.updateTestCase(10L, 5L, updateRequest);

        assertEquals(5L, response.getId());
        assertEquals(10L, response.getProblemId());
        assertEquals(originalCreatedAt, response.getCreatedAt());
    }

    @Test
    @DisplayName("11. Update rejects a test case belonging to another problem")
    void testUpdateRejectsTestCaseBelongingToAnotherProblem() {
        TestCaseRequest updateRequest = new TestCaseRequest("in", "out", false, 0);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.empty());

        assertThrows(TestCaseNotFoundException.class, () -> testCaseService.updateTestCase(10L, 5L, updateRequest));
        verify(testCaseRepository, never()).save(any());
    }

    @Test
    @DisplayName("12. Delete a test case successfully")
    void testDeleteTestCaseSuccessfully() {
        TestCase existingTc = createTestCase(5L, 10L, "in", "out", false, 1);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.of(existingTc));

        testCaseService.deleteTestCase(10L, 5L);

        verify(testCaseRepository).delete(existingTc);
        verify(problemRepository, never()).delete(any());
    }

    @Test
    @DisplayName("13. Delete rejects a nonexistent test case")
    void testDeleteRejectsNonexistentTestCase() {
        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(99L, 10L)).thenReturn(Optional.empty());

        assertThrows(TestCaseNotFoundException.class, () -> testCaseService.deleteTestCase(10L, 99L));
        verify(testCaseRepository, never()).delete(any());
    }

    @Test
    @DisplayName("14. Delete rejects a test case belonging to another problem")
    void testDeleteRejectsTestCaseBelongingToAnotherProblem() {
        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findByIdAndProblemId(5L, 10L)).thenReturn(Optional.empty());

        assertThrows(TestCaseNotFoundException.class, () -> testCaseService.deleteTestCase(10L, 5L));
        verify(testCaseRepository, never()).delete(any());
    }

    @Test
    @DisplayName("15. Multiline input and expected output are preserved without trimming")
    void testMultilineInputAndOutputPreserved() {
        String multilineIn = "3\n1 2\n3 4\n5 6\n";
        String multilineOut = "3\n7\n11\n";
        TestCaseRequest request = new TestCaseRequest(multilineIn, multilineOut, false, 1);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.save(any(TestCase.class))).thenAnswer(invocation -> {
            TestCase tc = invocation.getArgument(0);
            tc.setId(77L);
            tc.setCreatedAt(LocalDateTime.now());
            return tc;
        });

        TestCaseResponse response = testCaseService.createTestCase(10L, request);

        assertEquals(multilineIn, response.getInputData());
        assertEquals(multilineOut, response.getExpectedOutput());
        assertTrue(response.getInputData().contains("\n1 2\n"));
    }

    @Test
    @DisplayName("16. Hidden and sample test cases are both returned to the Admin service")
    void testHiddenAndSampleBothReturnedToAdmin() {
        TestCase sampleCase = createTestCase(1L, 10L, "sample in", "sample out", false, 0);
        TestCase hiddenCase1 = createTestCase(2L, 10L, "hidden in 1", "hidden out 1", true, 1);
        TestCase hiddenCase2 = createTestCase(3L, 10L, "hidden in 2", "hidden out 2", true, 2);

        when(problemRepository.findById(10L)).thenReturn(Optional.of(existingProblem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(10L))
                .thenReturn(List.of(sampleCase, hiddenCase1, hiddenCase2));

        List<TestCaseResponse> responses = testCaseService.getTestCasesByProblemId(10L);

        assertEquals(3, responses.size());
        assertFalse(responses.get(0).isHidden());
        assertTrue(responses.get(1).isHidden());
        assertTrue(responses.get(2).isHidden());
    }

    @Test
    @DisplayName("Invalid problemId or testCaseId <= 0 throws ValidationException")
    void testInvalidIdParametersThrowValidationException() {
        assertThrows(ValidationException.class, () -> testCaseService.getTestCasesByProblemId(-1L));
        assertThrows(ValidationException.class, () -> testCaseService.getTestCasesByProblemId(0L));
        assertThrows(ValidationException.class, () -> testCaseService.getTestCaseById(10L, -5L));
        assertThrows(ValidationException.class, () -> testCaseService.createTestCase(0L, new TestCaseRequest("a", "b", false, 0)));
        assertThrows(ValidationException.class, () -> testCaseService.deleteTestCase(10L, 0L));
    }
}

