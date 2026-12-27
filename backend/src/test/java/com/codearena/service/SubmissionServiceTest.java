package com.codearena.service;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.dto.SubmissionDetailResponse;
import com.codearena.dto.SubmissionHistoryResponse;
import com.codearena.dto.SubmissionRequest;
import com.codearena.dto.SubmissionResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.Submission;
import com.codearena.entity.TestCase;
import com.codearena.entity.User;
import com.codearena.exception.SubmissionNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.TestCaseRepository;
import com.codearena.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.charset.StandardCharsets;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubmissionServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProblemRepository problemRepository;

    @Mock
    private TestCaseRepository testCaseRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private CodeExecutionService codeExecutionService;

    @InjectMocks
    private SubmissionService submissionService;

    private User student;

    @BeforeEach
    void setUp() {
        student = new User();
        student.setId(12L);
        student.setUsername("student_one");
        student.setRole("STUDENT");
    }

    @Test
    void historyUsesAuthenticatedStudentsIdAndReturnsProblemTitle() {
        Submission submission = submission(31L, 12L, 8L);
        Problem problem = new Problem();
        problem.setId(8L);
        problem.setTitle("Array Challenge");
        problem.setDifficulty(ProblemDifficulty.MEDIUM);
        problem.setTopic("Arrays");
        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(submissionRepository.findAllByUserIdOrderBySubmittedAtDescIdDesc(12L))
                .thenReturn(List.of(submission));
        when(problemRepository.findAllById(List.of(8L))).thenReturn(List.of(problem));

        List<SubmissionHistoryResponse> history = submissionService.getSubmissionHistory("student_one");

        assertEquals(1, history.size());
        assertEquals(31L, history.get(0).getId());
        assertEquals("Array Challenge", history.get(0).getProblemTitle());
        assertEquals("Medium", history.get(0).getDifficulty());
        assertEquals("Arrays", history.get(0).getTopic());
        verify(submissionRepository).findAllByUserIdOrderBySubmittedAtDescIdDesc(12L);
        verify(problemRepository, times(1)).findAllById(List.of(8L));
    }

    @Test
    void historyHandlesMissingProblemAndNullMetadataSafely() {
        Submission missingProblemSub = submission(41L, 12L, 999L);
        Submission blankTopicSub = submission(42L, 12L, 8L);
        Problem partialProblem = new Problem();
        partialProblem.setId(8L);
        partialProblem.setTitle("Fallback Topic Problem");
        partialProblem.setDifficulty(null);
        partialProblem.setTopic("   ");

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(submissionRepository.findAllByUserIdOrderBySubmittedAtDescIdDesc(12L))
                .thenReturn(List.of(missingProblemSub, blankTopicSub));
        when(problemRepository.findAllById(List.of(999L, 8L))).thenReturn(List.of(partialProblem));

        List<SubmissionHistoryResponse> history = submissionService.getSubmissionHistory("student_one");

        assertEquals(2, history.size());
        assertEquals("Problem #999", history.get(0).getProblemTitle());
        assertNull(history.get(0).getDifficulty());
        assertNull(history.get(0).getTopic());

        assertEquals("Fallback Topic Problem", history.get(1).getProblemTitle());
        assertNull(history.get(1).getDifficulty());
        assertEquals(Problem.DEFAULT_TOPIC, history.get(1).getTopic());
    }

    @Test
    void studentCannotRetrieveAnotherStudentsSubmissionOrSourceCode() {
        Submission otherStudentsSubmission = submission(31L, 99L, 8L);
        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(submissionRepository.findById(31L)).thenReturn(Optional.of(otherStudentsSubmission));

        assertThrows(
                SubmissionNotFoundException.class,
                () -> submissionService.getSubmission(31L, "student_one")
        );
        verifyNoInteractions(problemRepository);
    }

    @Test
    void ownedSubmissionDetailsIncludeSourceCodeAndProblemTitle() {
        Submission submission = submission(31L, 12L, 8L);
        submission.setSourceCode("class Solution {}");
        Problem problem = new Problem();
        problem.setId(8L);
        problem.setTitle("Array Challenge");
        problem.setDifficulty(ProblemDifficulty.HARD);
        problem.setTopic("Dynamic Programming");
        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(submissionRepository.findById(31L)).thenReturn(Optional.of(submission));
        when(problemRepository.findById(8L)).thenReturn(Optional.of(problem));

        SubmissionDetailResponse details = submissionService.getSubmission(31L, "student_one");

        assertEquals("class Solution {}", details.getSourceCode());
        assertEquals("Array Challenge", details.getProblemTitle());
        assertEquals("Hard", details.getDifficulty());
        assertEquals("Dynamic Programming", details.getTopic());
        assertEquals(31L, details.getId());
    }

    @Test
    void nonStudentCannotRetrieveSubmissionHistory() {
        User administrator = new User();
        administrator.setId(99L);
        administrator.setUsername("admin");
        administrator.setRole("ADMIN");
        when(userRepository.findByUsernameIgnoreCase("admin")).thenReturn(Optional.of(administrator));

        assertThrows(
                AccessDeniedException.class,
                () -> submissionService.getSubmissionHistory("admin")
        );
        verifyNoInteractions(submissionRepository, problemRepository);
    }

    @Test
    void submitAllTestCasesPassYieldsAccepted() {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);
        problem.setTitle("Two Sum");

        TestCase sampleCase = new TestCase();
        sampleCase.setId(1L);
        sampleCase.setProblemId(problemId);
        sampleCase.setInputData("2 7 11 15\n9");
        sampleCase.setExpectedOutput("0 1");
        sampleCase.setHidden(false);
        sampleCase.setSortOrder(0);

        TestCase hiddenCase = new TestCase();
        hiddenCase.setId(2L);
        hiddenCase.setProblemId(problemId);
        hiddenCase.setInputData("3 2 4\n6");
        hiddenCase.setExpectedOutput("1 2");
        hiddenCase.setHidden(true);
        hiddenCase.setSortOrder(1);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of(sampleCase, hiddenCase));
        when(submissionRepository.save(org.mockito.ArgumentMatchers.any(Submission.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CodeExecutionResponse sampleExec = new CodeExecutionResponse();
        sampleExec.setStatus("SUCCESS");
        sampleExec.setStdout("0 1\n");
        sampleExec.setTime("10 ms");

        CodeExecutionResponse hiddenExec = new CodeExecutionResponse();
        hiddenExec.setStatus("SUCCESS");
        hiddenExec.setStdout("1 2\n");
        hiddenExec.setTime("15 ms");

        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.argThat(req -> 
                req != null && "2 7 11 15\n9".equals(req.getStdin())))).thenReturn(sampleExec);
        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.argThat(req -> 
                req != null && "3 2 4\n6".equals(req.getStdin())))).thenReturn(hiddenExec);

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("class Solution {}");

        SubmissionResponse response = submissionService.submit(request, "student_one");

        assertEquals("ACCEPTED", response.getStatus());
        assertEquals(2, response.getPassedTestCases());
        assertEquals(2, response.getTotalTestCases());
    }

    @Test
    void submitSamplePassesHiddenFailsYieldsWrongAnswer() {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);
        problem.setTitle("Two Sum");

        TestCase sampleCase = new TestCase();
        sampleCase.setId(1L);
        sampleCase.setProblemId(problemId);
        sampleCase.setInputData("2 7 11 15\n9");
        sampleCase.setExpectedOutput("0 1");
        sampleCase.setHidden(false);
        sampleCase.setSortOrder(0);

        TestCase hiddenCase = new TestCase();
        hiddenCase.setId(2L);
        hiddenCase.setProblemId(problemId);
        hiddenCase.setInputData("3 2 4\n6");
        hiddenCase.setExpectedOutput("1 2");
        hiddenCase.setHidden(true);
        hiddenCase.setSortOrder(1);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of(sampleCase, hiddenCase));
        when(submissionRepository.save(org.mockito.ArgumentMatchers.any(Submission.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CodeExecutionResponse sampleExec = new CodeExecutionResponse();
        sampleExec.setStatus("SUCCESS");
        sampleExec.setStdout("0 1\n");
        sampleExec.setTime("10 ms");

        // Hidden execution produces wrong answer
        CodeExecutionResponse hiddenExec = new CodeExecutionResponse();
        hiddenExec.setStatus("SUCCESS");
        hiddenExec.setStdout("0 0\n"); // Wrong!
        hiddenExec.setTime("12 ms");

        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.argThat(req -> 
                req != null && "2 7 11 15\n9".equals(req.getStdin())))).thenReturn(sampleExec);
        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.argThat(req -> 
                req != null && "3 2 4\n6".equals(req.getStdin())))).thenReturn(hiddenExec);

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("class Solution {}");

        SubmissionResponse response = submissionService.submit(request, "student_one");

        assertEquals("WRONG_ANSWER", response.getStatus());
        assertEquals(1, response.getPassedTestCases());
        assertEquals(2, response.getTotalTestCases());
    }

    @Test
    void submitCompileErrorYieldsCompilationError() {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);

        TestCase sampleCase = new TestCase();
        sampleCase.setId(1L);
        sampleCase.setProblemId(problemId);
        sampleCase.setInputData("1 2");
        sampleCase.setExpectedOutput("3");
        sampleCase.setHidden(false);
        sampleCase.setSortOrder(0);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of(sampleCase));
        when(submissionRepository.save(org.mockito.ArgumentMatchers.any(Submission.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CodeExecutionResponse compileErrorExec = new CodeExecutionResponse();
        compileErrorExec.setStatus("COMPILE_ERROR");
        compileErrorExec.setCompileOutput("SyntaxError: unexpected token");

        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.any(CodeExecutionRequest.class)))
                .thenReturn(compileErrorExec);

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("invalid code");

        SubmissionResponse response = submissionService.submit(request, "student_one");

        assertEquals("COMPILATION_ERROR", response.getStatus());
        assertEquals(0, response.getPassedTestCases());
        assertEquals(1, response.getTotalTestCases());
    }

    @Test
    void submitRuntimeErrorYieldsRuntimeError() {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);

        TestCase sampleCase = new TestCase();
        sampleCase.setId(1L);
        sampleCase.setProblemId(problemId);
        sampleCase.setInputData("1 2");
        sampleCase.setExpectedOutput("3");
        sampleCase.setHidden(false);
        sampleCase.setSortOrder(0);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of(sampleCase));
        when(submissionRepository.save(org.mockito.ArgumentMatchers.any(Submission.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CodeExecutionResponse runtimeErrorExec = new CodeExecutionResponse();
        runtimeErrorExec.setStatus("RUNTIME_ERROR");
        runtimeErrorExec.setStderr("java.lang.ArithmeticException: / by zero");

        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.any(CodeExecutionRequest.class)))
                .thenReturn(runtimeErrorExec);

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("class Solution { public static void main(String[] args) { int x = 1 / 0; } }");

        SubmissionResponse response = submissionService.submit(request, "student_one");

        assertEquals("RUNTIME_ERROR", response.getStatus());
        assertEquals(0, response.getPassedTestCases());
        assertEquals(1, response.getTotalTestCases());
    }

    @Test
    void submitAcceptedTracksPeakMemoryAcrossTestCasesAscending() {
        SubmissionResponse response = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", 1200, null),
                execResponse("SUCCESS", "1 2\n", "15 ms", 2048, null)
        );

        assertEquals("ACCEPTED", response.getStatus());
        assertEquals(2048L, response.getMemoryKb());
        assertEquals(25L, response.getExecutionTimeMs());
    }

    @Test
    void submitAcceptedTracksPeakMemoryAcrossTestCasesDescending() {
        SubmissionResponse response = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", 2048, null),
                execResponse("SUCCESS", "1 2\n", "15 ms", 1200, null)
        );

        assertEquals("ACCEPTED", response.getStatus());
        assertEquals(2048L, response.getMemoryKb());
    }

    @Test
    void submitWrongAnswerCapturesPeakMemoryIncludingFailingCase() {
        SubmissionResponse response = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", 1500, null),
                execResponse("SUCCESS", "0 0\n", "12 ms", 3072, null)
        );

        assertEquals("WRONG_ANSWER", response.getStatus());
        assertEquals(1, response.getPassedTestCases());
        assertEquals(3072L, response.getMemoryKb());
    }

    @Test
    void submitWithNullMemoryAcrossAllTestCasesPersistsNull() {
        SubmissionResponse response = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", null, null),
                execResponse("SUCCESS", "1 2\n", "15 ms", null, null)
        );

        assertEquals("ACCEPTED", response.getStatus());
        assertNull(response.getMemoryKb());
    }

    @Test
    void submitWithMixedNullAndValidMemoryUsesValidPeak() {
        SubmissionResponse firstNull = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", null, null),
                execResponse("SUCCESS", "1 2\n", "15 ms", 1024, null)
        );
        assertEquals(1024L, firstNull.getMemoryKb());

        SubmissionResponse secondNull = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", 1024, null),
                execResponse("SUCCESS", "1 2\n", "15 ms", null, null)
        );
        assertEquals(1024L, secondNull.getMemoryKb());
    }

    @Test
    void submitWithZeroMemoryPreservesZeroAndPrefersHigherMemory() {
        SubmissionResponse onlyZero = runSingleTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "5 ms", 0, null)
        );
        assertEquals("ACCEPTED", onlyZero.getStatus());
        assertEquals(0L, onlyZero.getMemoryKb());

        SubmissionResponse zeroAndPositive = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "5 ms", 0, null),
                execResponse("SUCCESS", "1 2\n", "10 ms", 1024, null)
        );
        assertEquals(1024L, zeroAndPositive.getMemoryKb());
    }

    @Test
    void submitIgnoresNegativeMemoryValue() {
        SubmissionResponse response = runSingleTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "5 ms", -512, null)
        );

        assertEquals("ACCEPTED", response.getStatus());
        assertNull(response.getMemoryKb());
    }

    @Test
    void submitCompileErrorLeavesMemoryNull() {
        SubmissionResponse response = runSingleTestCaseSubmission(
                execResponse("COMPILE_ERROR", "", "0 ms", 4096, "SyntaxError: unexpected token")
        );

        assertEquals("COMPILATION_ERROR", response.getStatus());
        assertNull(response.getMemoryKb());
    }

    @Test
    void submitRuntimeErrorCapturesMemory() {
        SubmissionResponse response = runSingleTestCaseSubmission(
                execResponse("RUNTIME_ERROR", "", "15 ms", 12000, null)
        );

        assertEquals("RUNTIME_ERROR", response.getStatus());
        assertEquals(12000L, response.getMemoryKb());
        assertEquals(15L, response.getExecutionTimeMs());
    }

    @Test
    void submitTimeLimitExceededCapturesMemoryOnlyWithoutCompileOutput() {
        SubmissionResponse runtimeTimeout = runSingleTestCaseSubmission(
                execResponse("TIME_LIMIT_EXCEEDED", "", "2001 ms", 15000, null)
        );
        assertEquals("TIME_LIMIT_EXCEEDED", runtimeTimeout.getStatus());
        assertEquals(15000L, runtimeTimeout.getMemoryKb());

        SubmissionResponse compileTimeout = runSingleTestCaseSubmission(
                execResponse("TIME_LIMIT_EXCEEDED", "", "2001 ms", 15000, "Compilation timed out")
        );
        assertEquals("TIME_LIMIT_EXCEEDED", compileTimeout.getStatus());
        assertNull(compileTimeout.getMemoryKb());
    }

    @Test
    void submitServerErrorOnLaterTestPreservesEarlierPeakMemory() {
        SubmissionResponse response = runTwoTestCaseSubmission(
                execResponse("SUCCESS", "0 1\n", "10 ms", 2048, null),
                execResponse("INTERNAL_ERROR", "", "0 ms", null, null)
        );

        assertEquals("SERVER_ERROR", response.getStatus());
        assertEquals(1, response.getPassedTestCases());
        assertEquals(2048L, response.getMemoryKb());
    }

    @Test
    void submitProblemWithNoTestCasesThrowsValidationExceptionWithoutSaving() {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of());

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("class Solution {}");

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> submissionService.submit(request, "student_one")
        );

        assertEquals("This problem does not have any test cases configured.", ex.getMessage());
        verifyNoInteractions(submissionRepository, codeExecutionService);
    }

    @Test
    void compilationErrorReturnsBoundedCompileOutputAndNoTestData() {
        String longCompileError = "E".repeat(SubmissionService.MAX_COMPILE_OUTPUT_BYTES + 250);
        CodeExecutionResponse exec = execResponse("COMPILE_ERROR", "", "0 ms", null, longCompileError);

        SubmissionResponse response = runSingleTestCaseSubmission(exec);

        assertEquals("COMPILATION_ERROR", response.getStatus());
        assertNull(response.getFailedTestCaseNumber());
        assertNull(response.getFailedTestCaseIsHidden());
        assertNotNull(response.getCompileOutput());
        assertEquals(SubmissionService.MAX_COMPILE_OUTPUT_BYTES,
                response.getCompileOutput().getBytes(StandardCharsets.UTF_8).length);
        assertNull(response.getStderr());
        assertNull(response.getFailedInput());
        assertNull(response.getFailedExpectedOutput());
        assertNull(response.getFailedActualOutput());
        assertEquals("Compilation failed. Review the compiler output and try again.",
                response.getDiagnosticMessage());
    }

    @Test
    void visibleWrongAnswerReturnsBoundedInputExpectedAndActualOutputs() {
        String longStdout = "X".repeat(SubmissionService.MAX_DIAGNOSTIC_FIELD_BYTES + 128);
        CodeExecutionResponse exec = execResponse("SUCCESS", longStdout, "42 ms", 1024, "");

        SubmissionResponse response = runSingleTestCaseSubmission(exec);

        assertEquals("WRONG_ANSWER", response.getStatus());
        assertEquals(1, response.getFailedTestCaseNumber());
        assertFalse(Boolean.TRUE.equals(response.getFailedTestCaseIsHidden()));
        assertEquals("1 2", response.getFailedInput());
        assertEquals("0 1", response.getFailedExpectedOutput());
        assertEquals(SubmissionService.MAX_DIAGNOSTIC_FIELD_BYTES,
                response.getFailedActualOutput().getBytes(StandardCharsets.UTF_8).length);
        assertNull(response.getStderr());
        assertNull(response.getCompileOutput());
        assertTrue(response.getDiagnosticMessage().contains("sample test case 1"));
    }

    @Test
    void hiddenWrongAnswerNeverExposesInputExpectedOrActualOutput() {
        CodeExecutionResponse sampleOk = execResponse("SUCCESS", "0 1", "20 ms", 512, "");
        CodeExecutionResponse hiddenWrong = execResponse("SUCCESS", "SECRET_LEAK_OUT", "25 ms", 640, "");

        SubmissionResponse response = runTwoTestCaseSubmission(sampleOk, hiddenWrong);

        assertEquals("WRONG_ANSWER", response.getStatus());
        assertEquals(1, response.getPassedTestCases());
        assertEquals(2, response.getFailedTestCaseNumber());
        assertTrue(Boolean.TRUE.equals(response.getFailedTestCaseIsHidden()));
        assertNull(response.getFailedInput());
        assertNull(response.getFailedExpectedOutput());
        assertNull(response.getFailedActualOutput());
        assertNull(response.getStderr());
        assertNull(response.getCompileOutput());
        assertEquals("Wrong answer on hidden test case 2.", response.getDiagnosticMessage());
    }

    @Test
    void visibleRuntimeErrorReturnsBoundedStderr() {
        CodeExecutionResponse exec = execResponse("RUNTIME_ERROR", "", "12 ms", 256, "");
        exec.setStderr("Exception in thread \"main\" java.lang.ArrayIndexOutOfBoundsException: "
                + "A".repeat(SubmissionService.MAX_DIAGNOSTIC_FIELD_BYTES + 200));

        SubmissionResponse response = runSingleTestCaseSubmission(exec);

        assertEquals("RUNTIME_ERROR", response.getStatus());
        assertEquals(1, response.getFailedTestCaseNumber());
        assertFalse(Boolean.TRUE.equals(response.getFailedTestCaseIsHidden()));
        assertNotNull(response.getStderr());
        assertEquals(SubmissionService.MAX_DIAGNOSTIC_FIELD_BYTES,
                response.getStderr().getBytes(StandardCharsets.UTF_8).length);
        assertNull(response.getFailedInput());
        assertNull(response.getFailedExpectedOutput());
        assertNull(response.getFailedActualOutput());
        assertEquals("Runtime error on sample test case 1.", response.getDiagnosticMessage());
    }

    @Test
    void hiddenRuntimeErrorNeverExposesStderrOrHiddenTestData() {
        CodeExecutionResponse sampleOk = execResponse("SUCCESS", "0 1", "10 ms", 256, "");
        CodeExecutionResponse hiddenRuntime = execResponse("RUNTIME_ERROR", "", "15 ms", 512, "");
        hiddenRuntime.setStderr("java.lang.RuntimeException: 3 2 4\n6");

        SubmissionResponse response = runTwoTestCaseSubmission(sampleOk, hiddenRuntime);

        assertEquals("RUNTIME_ERROR", response.getStatus());
        assertEquals(2, response.getFailedTestCaseNumber());
        assertTrue(Boolean.TRUE.equals(response.getFailedTestCaseIsHidden()));
        assertNull(response.getStderr());
        assertNull(response.getFailedInput());
        assertNull(response.getFailedExpectedOutput());
        assertNull(response.getFailedActualOutput());
        assertEquals("Runtime error on hidden test case 2.", response.getDiagnosticMessage());
    }

    @Test
    void hiddenTimeLimitExceededReturnsMetadataOnly() {
        CodeExecutionResponse sampleOk = execResponse("SUCCESS", "0 1", "10 ms", 256, "");
        CodeExecutionResponse hiddenTle = execResponse("TIME_LIMIT_EXCEEDED", "", "2000 ms", 1024, "");
        hiddenTle.setStderr("hidden stderr");

        SubmissionResponse response = runTwoTestCaseSubmission(sampleOk, hiddenTle);

        assertEquals("TIME_LIMIT_EXCEEDED", response.getStatus());
        assertEquals(2, response.getFailedTestCaseNumber());
        assertTrue(Boolean.TRUE.equals(response.getFailedTestCaseIsHidden()));
        assertNull(response.getStderr());
        assertNull(response.getFailedInput());
        assertNull(response.getFailedExpectedOutput());
        assertNull(response.getFailedActualOutput());
        assertEquals("Time limit exceeded on hidden test case 2.", response.getDiagnosticMessage());
    }

    @Test
    void infrastructureFailuresReturnSanitizedProviderNeutralMessages() {
        CodeExecutionResponse busy = execResponse("SERVER_BUSY", "", "0 ms", null, "");
        busy.setStderr("HTTP 429 from https://api.onlinecompiler.io secret");
        SubmissionResponse busyRes = runSingleTestCaseSubmission(busy);
        assertEquals("SERVER_BUSY", busyRes.getStatus());
        assertNull(busyRes.getFailedTestCaseNumber());
        assertNull(busyRes.getStderr());
        assertEquals("The code execution service is currently busy. Please wait a moment and try again.",
                busyRes.getDiagnosticMessage());

        CodeExecutionResponse internal = execResponse("INTERNAL_ERROR", "", "0 ms", null, "");
        internal.setStderr("Missing CODE_EXECUTION_API_KEY.");
        SubmissionResponse internalRes = runSingleTestCaseSubmission(internal);
        assertEquals("SERVER_ERROR", internalRes.getStatus());
        assertNull(internalRes.getStderr());
        assertFalse(internalRes.getDiagnosticMessage().contains("CODE_EXECUTION_API_KEY"));
        assertFalse(internalRes.getDiagnosticMessage().contains("onlinecompiler"));

        CodeExecutionResponse missing = execResponse("TOOLCHAIN_MISSING", "", "0 ms", null, "");
        SubmissionResponse missingRes = runSingleTestCaseSubmission(missing);
        assertEquals("MISSING_TOOLCHAIN", missingRes.getStatus());
        assertEquals("The selected programming language runtime is currently unavailable.",
                missingRes.getDiagnosticMessage());
    }

    @Test
    void acceptedSubmissionLeavesAllDiagnosticFieldsNull() {
        CodeExecutionResponse exec = execResponse("SUCCESS", "0 1", "18 ms", 512, "");

        SubmissionResponse response = runSingleTestCaseSubmission(exec);

        assertEquals("ACCEPTED", response.getStatus());
        assertNull(response.getFailedTestCaseNumber());
        assertNull(response.getFailedTestCaseIsHidden());
        assertNull(response.getCompileOutput());
        assertNull(response.getStderr());
        assertNull(response.getFailedInput());
        assertNull(response.getFailedExpectedOutput());
        assertNull(response.getFailedActualOutput());
        assertNull(response.getDiagnosticMessage());
    }

    private SubmissionResponse runSingleTestCaseSubmission(CodeExecutionResponse exec) {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);

        TestCase sampleCase = new TestCase();
        sampleCase.setId(1L);
        sampleCase.setProblemId(problemId);
        sampleCase.setInputData("1 2");
        sampleCase.setExpectedOutput("0 1");
        sampleCase.setHidden(false);
        sampleCase.setSortOrder(0);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of(sampleCase));
        when(submissionRepository.save(org.mockito.ArgumentMatchers.any(Submission.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.any(CodeExecutionRequest.class)))
                .thenReturn(exec);

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("class Solution {}");

        return submissionService.submit(request, "student_one");
    }

    private SubmissionResponse runTwoTestCaseSubmission(
            CodeExecutionResponse sampleExec,
            CodeExecutionResponse hiddenExec
    ) {
        Long problemId = 10L;
        Problem problem = new Problem();
        problem.setId(problemId);

        TestCase sampleCase = new TestCase();
        sampleCase.setId(1L);
        sampleCase.setProblemId(problemId);
        sampleCase.setInputData("2 7 11 15\n9");
        sampleCase.setExpectedOutput("0 1");
        sampleCase.setHidden(false);
        sampleCase.setSortOrder(0);

        TestCase hiddenCase = new TestCase();
        hiddenCase.setId(2L);
        hiddenCase.setProblemId(problemId);
        hiddenCase.setInputData("3 2 4\n6");
        hiddenCase.setExpectedOutput("1 2");
        hiddenCase.setHidden(true);
        hiddenCase.setSortOrder(1);

        when(userRepository.findByUsernameIgnoreCase("student_one")).thenReturn(Optional.of(student));
        when(problemRepository.findById(problemId)).thenReturn(Optional.of(problem));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId))
                .thenReturn(List.of(sampleCase, hiddenCase));
        when(submissionRepository.save(org.mockito.ArgumentMatchers.any(Submission.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.argThat(req ->
                req != null && "2 7 11 15\n9".equals(req.getStdin())))).thenReturn(sampleExec);
        when(codeExecutionService.execute(org.mockito.ArgumentMatchers.argThat(req ->
                req != null && "3 2 4\n6".equals(req.getStdin())))).thenReturn(hiddenExec);

        SubmissionRequest request = new SubmissionRequest();
        request.setProblemId(problemId);
        request.setLanguage("java");
        request.setSourceCode("class Solution {}");

        return submissionService.submit(request, "student_one");
    }

    private CodeExecutionResponse execResponse(
            String status, String stdout, String time, Integer memory, String compileOutput
    ) {
        CodeExecutionResponse response = new CodeExecutionResponse();
        response.setStatus(status);
        response.setStdout(stdout);
        response.setTime(time);
        response.setMemory(memory);
        response.setCompileOutput(compileOutput);
        return response;
    }

    private Submission submission(Long id, Long userId, Long problemId) {
        Submission submission = new Submission();
        submission.setId(id);
        submission.setUserId(userId);
        submission.setProblemId(problemId);
        submission.setLanguage("java");
        submission.setStatus("ACCEPTED");
        submission.setTotalTestCases(4);
        submission.setPassedTestCases(4);
        submission.setExecutionTimeMs(25L);
        return submission;
    }
}
