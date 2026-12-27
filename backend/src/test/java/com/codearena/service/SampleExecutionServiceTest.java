package com.codearena.service;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.dto.SampleExecutionRequest;
import com.codearena.dto.SampleExecutionResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.TestCase;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.TestCaseRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SampleExecutionServiceTest {

    @Mock
    private ProblemRepository problemRepository;

    @Mock
    private TestCaseRepository testCaseRepository;

    @Mock
    private CodeExecutionService codeExecutionService;

    @InjectMocks
    private SampleExecutionService sampleExecutionService;

    private Problem problem;
    private TestCase sample1;
    private TestCase sample2;

    @BeforeEach
    void setUp() {
        problem = new Problem();
        problem.setId(11L);
        problem.setTitle("Two Sum");

        sample1 = visibleCase(101L, 11L, 1, "4\n2 7 11 15\n9", "0 1");
        sample2 = visibleCase(102L, 11L, 2, "3\n3 2 4\n6", "1 2");
    }

    @Test
    @DisplayName("All visible samples pass sequentially with accurate counts and timing")
    void allSamplesPassSequentially() {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(argThat(req -> req != null && sample1.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "0 1\n", "", "", "120 ms", 1024));
        when(codeExecutionService.execute(argThat(req -> req != null && sample2.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "1 2", "", "", "140 ms", 2048));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("PASSED", response.getOverallStatus());
        assertEquals(2, response.getPassedCount());
        assertEquals(2, response.getTotalCount());
        assertEquals(2, response.getEvaluatedCount());
        assertNull(response.getCompileOutput());
        assertNull(response.getDiagnosticMessage());
        assertEquals(2, response.getCases().size());
        assertTrue(response.getCases().get(0).isPassed());
        assertEquals(1, response.getCases().get(0).getCaseNumber());
        assertEquals(120L, response.getCases().get(0).getExecutionTimeMs());
        assertEquals(1024L, response.getCases().get(0).getMemoryKb());
        assertTrue(response.getCases().get(1).isPassed());
        assertEquals(2, response.getCases().get(1).getCaseNumber());

        InOrder order = inOrder(codeExecutionService);
        order.verify(codeExecutionService).execute(argThat(req -> sample1.getInputData().equals(req.getStdin())));
        order.verify(codeExecutionService).execute(argThat(req -> sample2.getInputData().equals(req.getStdin())));
        verify(testCaseRepository, never()).findAllByProblemIdOrderBySortOrderAscIdAsc(any());
    }

    @Test
    @DisplayName("First sample passes and second fails with WRONG_ANSWER")
    void firstPassesSecondWrongAnswer() {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(argThat(req -> req != null && sample1.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "0 1", "", "", "50 ms", 512));
        when(codeExecutionService.execute(argThat(req -> req != null && sample2.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "0 2", "", "", "60 ms", 512));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("WRONG_ANSWER", response.getOverallStatus());
        assertEquals(1, response.getPassedCount());
        assertEquals(2, response.getTotalCount());
        assertEquals(2, response.getEvaluatedCount());
        assertTrue(response.getCases().get(0).isPassed());
        assertFalse(response.getCases().get(1).isPassed());
        assertEquals("WRONG_ANSWER", response.getCases().get(1).getStatus());
        assertEquals("1 2", response.getCases().get(1).getExpectedOutput());
        assertEquals("0 2", response.getCases().get(1).getActualOutput());
    }

    @Test
    @DisplayName("Output comparison uses identical line-ending and trailing-whitespace normalization")
    void outputNormalizationMatchesSubmissionRules() {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(exec("SUCCESS", "0 1   \r\n\r\n", "", "", "30 ms", 256));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("PASSED", response.getOverallStatus());
        assertEquals(1, response.getPassedCount());
    }

    @Test
    @DisplayName("Empty sample input works for problems like Hello World")
    void emptyInputHelloWorldPasses() {
        TestCase helloSample = visibleCase(1L, 1L, 1, "", "Hello World");
        when(problemRepository.findById(1L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(1L))
                .thenReturn(List.of(helloSample));
        when(codeExecutionService.execute(argThat(req -> req != null && "".equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "Hello World\n", "", "", "20 ms", 256));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                1L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("PASSED", response.getOverallStatus());
        assertEquals(1, response.getPassedCount());
        assertEquals("", response.getCases().get(0).getInputData());
        assertEquals("Hello World", response.getCases().get(0).getExpectedOutput());
    }

    @Test
    @DisplayName("COMPILE_ERROR stops further provider calls and returns bounded compileOutput")
    void compileErrorShortCircuits() {
        String longError = "C".repeat(SampleExecutionService.MAX_COMPILE_OUTPUT_BYTES + 200);
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(exec("COMPILE_ERROR", "", "", longError, "0 ms", null));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "broken")
        );

        assertEquals("COMPILE_ERROR", response.getOverallStatus());
        assertEquals(0, response.getPassedCount());
        assertEquals(2, response.getTotalCount());
        assertEquals(1, response.getEvaluatedCount());
        assertEquals(1, response.getCases().size());
        assertNotNull(response.getCompileOutput());
        assertEquals(SampleExecutionService.MAX_COMPILE_OUTPUT_BYTES,
                response.getCompileOutput().getBytes(StandardCharsets.UTF_8).length);
        verify(codeExecutionService, times(1)).execute(any(CodeExecutionRequest.class));
    }

    @Test
    @DisplayName("SERVER_BUSY stops further calls and sanitizes message")
    void serverBusyShortCircuits() {
        assertInfraShortCircuit(
                "SERVER_BUSY",
                "HTTP 429 from https://api.onlinecompiler.io",
                "The code execution service is currently busy. Please wait a moment and try again."
        );
    }

    @Test
    @DisplayName("INTERNAL_ERROR stops further calls and hides internal secrets")
    void internalErrorShortCircuits() {
        assertInfraShortCircuit(
                "INTERNAL_ERROR",
                "Missing CODE_EXECUTION_API_KEY.",
                "The code execution service encountered an unexpected error. Please try again later."
        );
    }

    @Test
    @DisplayName("TOOLCHAIN_MISSING stops further calls with safe message")
    void toolchainMissingShortCircuits() {
        assertInfraShortCircuit(
                "TOOLCHAIN_MISSING",
                "gcc not found on /usr/bin",
                "The selected programming language runtime is currently unavailable."
        );
    }

    @Test
    @DisplayName("Null execution response is treated as INTERNAL_ERROR and never PASSED")
    void nullExecutionResponseShortCircuitsAsInternalError() {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class))).thenReturn(null);

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("INTERNAL_ERROR", response.getOverallStatus());
        assertEquals(0, response.getPassedCount());
        assertEquals(1, response.getEvaluatedCount());
        assertFalse(response.getCases().get(0).isPassed());
        verify(codeExecutionService, times(1)).execute(any(CodeExecutionRequest.class));
    }

    @Test
    @DisplayName("RUNTIME_ERROR reports bounded stderr and continues to remaining visible sample")
    void runtimeErrorReportsBoundedStderrAndContinues() {
        String longStderr = "E".repeat(SampleExecutionService.MAX_SAMPLE_FIELD_BYTES + 100);
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(argThat(req -> req != null && sample1.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("RUNTIME_ERROR", "", longStderr, "", "15 ms", 512));
        when(codeExecutionService.execute(argThat(req -> req != null && sample2.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "1 2", "", "", "25 ms", 512));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("RUNTIME_ERROR", response.getOverallStatus());
        assertEquals(1, response.getPassedCount());
        assertEquals(2, response.getTotalCount());
        assertEquals(2, response.getEvaluatedCount());
        assertEquals("RUNTIME_ERROR", response.getCases().get(0).getStatus());
        assertEquals(SampleExecutionService.MAX_SAMPLE_FIELD_BYTES,
                response.getCases().get(0).getStderr().getBytes(StandardCharsets.UTF_8).length);
        assertEquals("PASSED", response.getCases().get(1).getStatus());
    }

    @Test
    @DisplayName("TIME_LIMIT_EXCEEDED reports timeout and continues to remaining visible sample")
    void timeoutReportsAndContinues() {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(argThat(req -> req != null && sample1.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("TIME_LIMIT_EXCEEDED", "", "provider timeout", "", "2000 ms", 512));
        when(codeExecutionService.execute(argThat(req -> req != null && sample2.getInputData().equals(req.getStdin()))))
                .thenReturn(exec("SUCCESS", "1 2", "", "", "20 ms", 256));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("TIME_LIMIT_EXCEEDED", response.getOverallStatus());
        assertEquals(1, response.getPassedCount());
        assertEquals(2, response.getTotalCount());
        assertEquals(2, response.getEvaluatedCount());
        assertEquals("TIME_LIMIT_EXCEEDED", response.getCases().get(0).getStatus());
        assertEquals("Time limit exceeded.", response.getCases().get(0).getStderr());
        assertTrue(response.getCases().get(1).isPassed());
    }

    @Test
    @DisplayName("Returns NO_SAMPLES cleanly when no visible samples exist")
    void noVisibleSamplesReturnsNoSamples() {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of());

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals("NO_SAMPLES", response.getOverallStatus());
        assertEquals(0, response.getPassedCount());
        assertEquals(0, response.getTotalCount());
        assertEquals(0, response.getEvaluatedCount());
        assertTrue(response.getCases().isEmpty());
        verifyNoInteractions(codeExecutionService);
    }

    @Test
    @DisplayName("Missing problem throws ProblemNotFoundException without touching test cases or execution")
    void missingProblemThrowsNotFound() {
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(
                ProblemNotFoundException.class,
                () -> sampleExecutionService.runSamples(999L, new SampleExecutionRequest("java", "class Solution {}"))
        );
        verifyNoInteractions(testCaseRepository, codeExecutionService);
    }

    @Test
    @DisplayName("Rejects invalid ID, blank inputs, and propagates CodeExecutionService validation errors")
    void rejectsInvalidInputs() {
        assertThrows(ValidationException.class,
                () -> sampleExecutionService.runSamples(0L, new SampleExecutionRequest("java", "class Solution {}")));
        assertThrows(ValidationException.class,
                () -> sampleExecutionService.runSamples(11L, null));
        assertThrows(ValidationException.class,
                () -> sampleExecutionService.runSamples(11L, new SampleExecutionRequest(" ", "code")));
        assertThrows(ValidationException.class,
                () -> sampleExecutionService.runSamples(11L, new SampleExecutionRequest("java", "   ")));
        verifyNoInteractions(problemRepository, testCaseRepository, codeExecutionService);

        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenThrow(new ValidationException("Unsupported programming language."));

        assertThrows(ValidationException.class,
                () -> sampleExecutionService.runSamples(11L, new SampleExecutionRequest("ruby", "puts 1")));
    }

    @Test
    @DisplayName("Defense-in-depth rejects any hidden test case returned unexpectedly")
    void rejectsHiddenTestCaseIfUnexpectedlyReturned() {
        TestCase hidden = visibleCase(999L, 11L, 3, "secret", "secret_out");
        hidden.setHidden(true);
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(hidden));

        assertThrows(IllegalStateException.class,
                () -> sampleExecutionService.runSamples(11L, new SampleExecutionRequest("java", "class Solution {}")));
        verifyNoInteractions(codeExecutionService);
    }

    private void assertInfraShortCircuit(String status, String rawStderr, String expectedMessage) {
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(11L))
                .thenReturn(List.of(sample1, sample2));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(exec(status, "", rawStderr, "", "0 ms", null));

        SampleExecutionResponse response = sampleExecutionService.runSamples(
                11L, new SampleExecutionRequest("java", "class Solution {}")
        );

        assertEquals(status, response.getOverallStatus());
        assertEquals(0, response.getPassedCount());
        assertEquals(2, response.getTotalCount());
        assertEquals(1, response.getEvaluatedCount());
        assertEquals(1, response.getCases().size());
        assertFalse(response.getCases().get(0).isPassed());
        assertNull(response.getCases().get(0).getStderr());
        assertEquals(expectedMessage, response.getDiagnosticMessage());
        verify(codeExecutionService, times(1)).execute(any(CodeExecutionRequest.class));
    }

    private TestCase visibleCase(Long id, Long problemId, int sortOrder, String input, String expected) {
        TestCase tc = new TestCase();
        tc.setId(id);
        tc.setProblemId(problemId);
        tc.setSortOrder(sortOrder);
        tc.setInputData(input);
        tc.setExpectedOutput(expected);
        tc.setHidden(false);
        return tc;
    }

    private CodeExecutionResponse exec(
            String status, String stdout, String stderr, String compileOutput, String time, Integer memory
    ) {
        CodeExecutionResponse response = new CodeExecutionResponse();
        response.setStatus(status);
        response.setStdout(stdout);
        response.setStderr(stderr);
        response.setCompileOutput(compileOutput);
        response.setTime(time);
        response.setMemory(memory);
        return response;
    }
}
