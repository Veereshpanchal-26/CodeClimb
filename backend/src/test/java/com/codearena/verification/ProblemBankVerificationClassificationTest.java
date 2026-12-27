package com.codearena.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.TestCase;
import com.codearena.repository.TestCaseRepository;
import com.codearena.service.CodeExecutionService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Focused offline unit tests verifying ProblemBankVerificationTest classification
 * and retry behavior without starting Spring, connecting to MySQL, or calling
 * the external execution API.
 */
class ProblemBankVerificationClassificationTest {

    private TestCaseRepository testCaseRepository;
    private CodeExecutionService codeExecutionService;
    private ProblemBankVerificationTest runner;

    @BeforeEach
    void setUp() {
        testCaseRepository = mock(TestCaseRepository.class);
        codeExecutionService = mock(CodeExecutionService.class);
        runner = new ProblemBankVerificationTest();
        runner.testCaseRepository = testCaseRepository;
        runner.codeExecutionService = codeExecutionService;
    }

    private Problem sampleProblem() {
        Problem problem = new Problem();
        problem.setId(1L);
        problem.setTitle("Hello World");
        problem.setDifficulty(ProblemDifficulty.EASY);
        return problem;
    }

    private TestCase sampleTestCase() {
        TestCase tc = new TestCase();
        tc.setProblemId(1L);
        tc.setInputData("");
        tc.setExpectedOutput("Hello World");
        tc.setHidden(false);
        tc.setSortOrder(1);
        return tc;
    }

    private CodeExecutionResponse response(String status, String stdout) {
        CodeExecutionResponse resp = new CodeExecutionResponse();
        resp.setStatus(status);
        resp.setStdout(stdout);
        return resp;
    }

    @Test
    @DisplayName("Exhausted INTERNAL_ERROR retries produce COULD NOT TEST, not FAIL")
    void exhaustedInternalErrorIsCouldNotTest() {
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(1L))
                .thenReturn(List.of(sampleTestCase()));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(response(CodeExecutionService.STATUS_INTERNAL_ERROR, ""));

        ProblemBankVerificationTest.ProblemResult result = runner.verifySingleProblem(sampleProblem(), 0L, 1);

        assertEquals(ProblemBankVerificationTest.STATUS_COULD_NOT_TEST, result.status());
        assertEquals(0, result.passed());
        assertEquals(0, result.failed());
        assertEquals(1, result.errors());
        assertEquals(2, result.apiCalls());
        verify(codeExecutionService, times(2)).execute(any(CodeExecutionRequest.class));
    }

    @Test
    @DisplayName("Transient INTERNAL_ERROR recovered on retry results in PASS")
    void transientInternalErrorRecoversOnRetry() {
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(1L))
                .thenReturn(List.of(sampleTestCase()));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(response(CodeExecutionService.STATUS_INTERNAL_ERROR, ""))
                .thenReturn(response(CodeExecutionService.STATUS_SUCCESS, "Hello World\n"));

        ProblemBankVerificationTest.ProblemResult result = runner.verifySingleProblem(sampleProblem(), 0L, 1);

        assertEquals(ProblemBankVerificationTest.STATUS_PASS, result.status());
        assertEquals(1, result.passed());
        assertEquals(0, result.failed());
        assertEquals(0, result.errors());
        assertEquals(2, result.apiCalls());
        verify(codeExecutionService, times(2)).execute(any(CodeExecutionRequest.class));
    }

    @Test
    @DisplayName("Genuine TIME_LIMIT_EXCEEDED stays FAIL and is not retried")
    void genuineTimeoutIsFailWithoutRetry() {
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(1L))
                .thenReturn(List.of(sampleTestCase()));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(response(CodeExecutionService.STATUS_TIME_LIMIT_EXCEEDED, ""));

        ProblemBankVerificationTest.ProblemResult result = runner.verifySingleProblem(sampleProblem(), 0L, 2);

        assertEquals(ProblemBankVerificationTest.STATUS_FAIL, result.status());
        assertEquals(0, result.passed());
        assertEquals(1, result.failed());
        assertEquals(0, result.errors());
        assertEquals(1, result.apiCalls());
        verify(codeExecutionService, times(1)).execute(any(CodeExecutionRequest.class));
    }

    @Test
    @DisplayName("Exhausted SERVER_BUSY retries produce COULD NOT TEST")
    void exhaustedServerBusyIsCouldNotTest() {
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(1L))
                .thenReturn(List.of(sampleTestCase()));
        when(codeExecutionService.execute(any(CodeExecutionRequest.class)))
                .thenReturn(response(CodeExecutionService.STATUS_SERVER_BUSY, ""));

        ProblemBankVerificationTest.ProblemResult result = runner.verifySingleProblem(sampleProblem(), 0L, 1);

        assertEquals(ProblemBankVerificationTest.STATUS_COULD_NOT_TEST, result.status());
        assertEquals(0, result.failed());
        assertEquals(1, result.errors());
        assertEquals(2, result.apiCalls());
        verify(codeExecutionService, times(2)).execute(any(CodeExecutionRequest.class));
    }
}
