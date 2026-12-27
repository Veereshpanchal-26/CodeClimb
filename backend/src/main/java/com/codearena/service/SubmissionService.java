package com.codearena.service;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.dto.SubmissionDetailResponse;
import com.codearena.dto.SubmissionHistoryResponse;
import com.codearena.dto.SubmissionRequest;
import com.codearena.dto.SubmissionResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.Submission;
import com.codearena.entity.TestCase;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.SubmissionNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.TestCaseRepository;
import com.codearena.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class SubmissionService {

    private static final Logger log = LoggerFactory.getLogger(SubmissionService.class);
    private static final Pattern RUNTIME_MILLIS_PATTERN = Pattern.compile("^(\\d+) ms$");
    static final int MAX_COMPILE_OUTPUT_BYTES = 8 * 1024;
    static final int MAX_DIAGNOSTIC_FIELD_BYTES = 4 * 1024;

    private final UserRepository userRepository;
    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;
    private final SubmissionRepository submissionRepository;
    private final CodeExecutionService codeExecutionService;

    public SubmissionService(
            UserRepository userRepository,
            ProblemRepository problemRepository,
            TestCaseRepository testCaseRepository,
            SubmissionRepository submissionRepository,
            CodeExecutionService codeExecutionService
    ) {
        this.userRepository = userRepository;
        this.problemRepository = problemRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.codeExecutionService = codeExecutionService;
    }

    public List<SubmissionHistoryResponse> getSubmissionHistory(String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        List<Submission> submissions =
                submissionRepository.findAllByUserIdOrderBySubmittedAtDescIdDesc(student.getId());
        if (submissions.isEmpty()) {
            return List.of();
        }

        List<Long> problemIds = submissions.stream()
                .map(Submission::getProblemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Problem> problemsById = problemRepository.findAllById(problemIds).stream()
                .collect(Collectors.toMap(Problem::getId, problem -> problem, (p1, p2) -> p1));

        return submissions.stream()
                .map(submission -> toHistoryResponse(submission, problemsById))
                .toList();
    }

    public SubmissionDetailResponse getSubmission(Long submissionId, String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        Submission submission = submissionRepository.findById(submissionId)
                .filter(candidate -> student.getId().equals(candidate.getUserId()))
                .orElseThrow(() -> new SubmissionNotFoundException(submissionId));

        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        SubmissionDetailResponse response = new SubmissionDetailResponse();
        populateHistoryResponse(response, submission, problem);
        response.setSourceCode(submission.getSourceCode());
        return response;
    }

    public SubmissionResponse submit(SubmissionRequest request, String authenticatedUsername) {
        validateRequest(request, authenticatedUsername);

        User user = userRepository.findByUsernameIgnoreCase(authenticatedUsername.trim())
                .orElseThrow(() -> new InvalidCredentialsException(
                        "Authenticated student account was not found."));
        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new InvalidCredentialsException("Only student accounts can submit solutions.");
        }

        Long problemId = request.getProblemId();
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));
        List<TestCase> testCases = testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problem.getId());
        if (testCases.isEmpty()) {
            throw new ValidationException("This problem does not have any test cases configured.");
        }

        Submission submission = new Submission();
        submission.setUserId(user.getId());
        submission.setProblemId(problem.getId());
        submission.setLanguage(request.getLanguage().trim());
        submission.setSourceCode(request.getSourceCode());
        submission.setStatus("PENDING");
        submission.setTotalTestCases(testCases.size());
        submission.setPassedTestCases(0);
        submission.setExecutionTimeMs(0L);
        submission.setMemoryKb(null);
        submission = submissionRepository.save(submission);

        submission.setStatus("RUNNING");
        submission = submissionRepository.save(submission);

        int passedTestCases = 0;
        long executionTimeMs = 0L;
        Long peakMemoryKb = null;
        String finalStatus = "ACCEPTED";
        SubmissionDiagnostics diagnostics = SubmissionDiagnostics.NONE;

        try {
            for (TestCase testCase : testCases) {
                int testCaseNumber = passedTestCases + 1;
                CodeExecutionRequest executionRequest = new CodeExecutionRequest();
                executionRequest.setSourceCode(request.getSourceCode());
                executionRequest.setLanguage(request.getLanguage());
                executionRequest.setStdin(testCase.getInputData());

                CodeExecutionResponse executionResponse = codeExecutionService.execute(executionRequest);
                if (executionResponse == null) {
                    throw new IllegalStateException("Code execution returned no response.");
                }

                String executionStatus = executionResponse.getStatus();
                if ("SUCCESS".equals(executionStatus)) {
                    executionTimeMs = addRuntimeIfAvailable(executionTimeMs, executionResponse);
                    peakMemoryKb = updatePeakMemoryIfAvailable(peakMemoryKb, executionResponse);
                    if (!normalizeOutput(executionResponse.getStdout())
                            .equals(normalizeOutput(testCase.getExpectedOutput()))) {
                        finalStatus = "WRONG_ANSWER";
                        diagnostics = buildWrongAnswerDiagnostics(testCase, testCaseNumber, executionResponse.getStdout());
                        break;
                    }
                    passedTestCases++;
                    continue;
                }

                if ("RUNTIME_ERROR".equals(executionStatus)) {
                    executionTimeMs = addRuntimeIfAvailable(executionTimeMs, executionResponse);
                    peakMemoryKb = updatePeakMemoryIfAvailable(peakMemoryKb, executionResponse);
                } else if ("TIME_LIMIT_EXCEEDED".equals(executionStatus)
                        && (executionResponse.getCompileOutput() == null
                        || executionResponse.getCompileOutput().isBlank())) {
                    executionTimeMs = addRuntimeIfAvailable(executionTimeMs, executionResponse);
                    peakMemoryKb = updatePeakMemoryIfAvailable(peakMemoryKb, executionResponse);
                }

                finalStatus = mapExecutionStatus(executionStatus);
                diagnostics = buildFailureDiagnostics(finalStatus, testCase, testCaseNumber, executionResponse);
                if ("SERVER_ERROR".equals(finalStatus)) {
                    log.warn("Submission {} received unexpected execution status {}.",
                            submission.getId(), executionStatus);
                }
                break;
            }
        } catch (ValidationException ex) {
            log.warn("Submission {} execution was rejected: {}", submission.getId(), ex.getMessage());
            persistFinalStatus(submission, "SERVER_ERROR", passedTestCases, executionTimeMs, peakMemoryKb,
                    infrastructureDiagnostics("SERVER_ERROR"));
            throw ex;
        } catch (RuntimeException ex) {
            log.error("Unexpected failure while executing submission {}.", submission.getId(), ex);
            finalStatus = "SERVER_ERROR";
            diagnostics = infrastructureDiagnostics(finalStatus);
        }

        return persistFinalStatus(submission, finalStatus, passedTestCases, executionTimeMs, peakMemoryKb, diagnostics);
    }

    private User requireStudent(String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidCredentialsException("Authentication is required to view submissions.");
        }
        User student = userRepository.findByUsernameIgnoreCase(authenticatedUsername.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated student account was not found."));
        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new AccessDeniedException("Only student accounts can view submissions.");
        }
        return student;
    }

    private SubmissionHistoryResponse toHistoryResponse(
            Submission submission,
            Map<Long, Problem> problemsById
    ) {
        SubmissionHistoryResponse response = new SubmissionHistoryResponse();
        Problem problem = problemsById.get(submission.getProblemId());
        populateHistoryResponse(response, submission, problem);
        return response;
    }

    private void populateHistoryResponse(
            SubmissionHistoryResponse response,
            Submission submission,
            Problem problem
    ) {
        String problemTitle = (problem != null && problem.getTitle() != null && !problem.getTitle().isBlank())
                ? problem.getTitle()
                : problemTitleFallback(submission.getProblemId());
        String difficulty = (problem != null && problem.getDifficulty() != null)
                ? problem.getDifficulty().getDisplayName()
                : null;
        String topic = null;
        if (problem != null) {
            topic = (problem.getTopic() != null && !problem.getTopic().isBlank())
                    ? problem.getTopic()
                    : Problem.DEFAULT_TOPIC;
        }

        response.setId(submission.getId());
        response.setProblemId(submission.getProblemId());
        response.setProblemTitle(problemTitle);
        response.setDifficulty(difficulty);
        response.setTopic(topic);
        response.setLanguage(submission.getLanguage());
        response.setStatus(submission.getStatus());
        response.setTotalTestCases(submission.getTotalTestCases());
        response.setPassedTestCases(submission.getPassedTestCases());
        response.setExecutionTimeMs(submission.getExecutionTimeMs());
        response.setMemoryKb(submission.getMemoryKb());
        response.setSubmittedAt(submission.getSubmittedAt());
    }

    private String problemTitleFallback(Long problemId) {
        return "Problem #" + problemId;
    }

    private void validateRequest(SubmissionRequest request, String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidCredentialsException("Authentication is required to submit a solution.");
        }
        if (request == null) {
            throw new ValidationException("Submission request is required.");
        }
        if (request.getProblemId() == null || request.getProblemId() <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
        if (request.getLanguage() == null || request.getLanguage().isBlank()) {
            throw new ValidationException("Programming language is required.");
        }
        if (request.getLanguage().trim().length() > 32) {
            throw new ValidationException("Programming language must be 32 characters or fewer.");
        }
        if (request.getSourceCode() == null || request.getSourceCode().isBlank()) {
            throw new ValidationException("Source code is required.");
        }
    }

    private String mapExecutionStatus(String executionStatus) {
        if (executionStatus == null) {
            return "SERVER_ERROR";
        }
        return switch (executionStatus) {
            case "COMPILE_ERROR" -> "COMPILATION_ERROR";
            case "RUNTIME_ERROR" -> "RUNTIME_ERROR";
            case "TIME_LIMIT_EXCEEDED" -> "TIME_LIMIT_EXCEEDED";
            case "TOOLCHAIN_MISSING" -> "MISSING_TOOLCHAIN";
            case "SERVER_BUSY" -> "SERVER_BUSY";
            case "INTERNAL_ERROR" -> "SERVER_ERROR";
            default -> "SERVER_ERROR";
        };
    }

    private String normalizeOutput(String output) {
        if (output == null || output.isEmpty()) {
            return "";
        }

        String[] lines = output.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            int end = lines[i].length();
            while (end > 0 && (lines[i].charAt(end - 1) == ' ' || lines[i].charAt(end - 1) == '\t')) {
                end--;
            }
            lines[i] = lines[i].substring(0, end);
        }

        int end = lines.length;
        while (end > 0 && lines[end - 1].isEmpty()) {
            end--;
        }
        return String.join("\n", java.util.Arrays.copyOf(lines, end));
    }

    private long addRuntimeIfAvailable(long accumulatedMillis, CodeExecutionResponse response) {
        OptionalLong runtimeMillis = parseRuntimeMillis(response.getTime());
        if (runtimeMillis.isEmpty()) {
            return accumulatedMillis;
        }
        long value = runtimeMillis.getAsLong();
        if (value > Long.MAX_VALUE - accumulatedMillis) {
            log.warn("Execution time metric exceeded the supported range; retaining the previous total.");
            return accumulatedMillis;
        }
        return accumulatedMillis + value;
    }

    private OptionalLong parseRuntimeMillis(String time) {
        if (time == null) {
            return OptionalLong.empty();
        }
        Matcher matcher = RUNTIME_MILLIS_PATTERN.matcher(time.trim());
        if (!matcher.matches()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(matcher.group(1)));
        } catch (NumberFormatException ex) {
            return OptionalLong.empty();
        }
    }

    private Long updatePeakMemoryIfAvailable(Long currentPeakKb, CodeExecutionResponse response) {
        Integer memory = response.getMemory();
        if (memory == null || memory < 0) {
            return currentPeakKb;
        }
        long value = memory.longValue();
        return currentPeakKb == null ? value : Math.max(currentPeakKb, value);
    }

    private SubmissionResponse persistFinalStatus(
            Submission submission,
            String status,
            int passedTestCases,
            long executionTimeMs,
            Long memoryKb,
            SubmissionDiagnostics diagnostics
    ) {
        submission.setStatus(status);
        submission.setPassedTestCases(passedTestCases);
        submission.setExecutionTimeMs(executionTimeMs);
        submission.setMemoryKb(memoryKb);

        Submission savedSubmission = submissionRepository.save(submission);
        SubmissionResponse response = new SubmissionResponse();
        response.setId(savedSubmission.getId());
        response.setProblemId(savedSubmission.getProblemId());
        response.setLanguage(savedSubmission.getLanguage());
        response.setStatus(savedSubmission.getStatus());
        response.setTotalTestCases(savedSubmission.getTotalTestCases());
        response.setPassedTestCases(savedSubmission.getPassedTestCases());
        response.setExecutionTimeMs(savedSubmission.getExecutionTimeMs());
        response.setMemoryKb(savedSubmission.getMemoryKb());
        response.setSubmittedAt(savedSubmission.getSubmittedAt());

        if (diagnostics != null) {
            response.setFailedTestCaseNumber(diagnostics.failedTestCaseNumber());
            response.setFailedTestCaseIsHidden(diagnostics.failedTestCaseIsHidden());
            response.setCompileOutput(diagnostics.compileOutput());
            response.setStderr(diagnostics.stderr());
            response.setFailedInput(diagnostics.failedInput());
            response.setFailedExpectedOutput(diagnostics.failedExpectedOutput());
            response.setFailedActualOutput(diagnostics.failedActualOutput());
            response.setDiagnosticMessage(diagnostics.diagnosticMessage());
        }
        return response;
    }

    private SubmissionDiagnostics buildWrongAnswerDiagnostics(
            TestCase testCase, int testCaseNumber, String actualOutput
    ) {
        if (testCase.isHidden()) {
            return new SubmissionDiagnostics(
                    testCaseNumber,
                    true,
                    null,
                    null,
                    null,
                    null,
                    null,
                    "Wrong answer on hidden test case " + testCaseNumber + "."
            );
        }
        return new SubmissionDiagnostics(
                testCaseNumber,
                false,
                null,
                null,
                truncateUtf8(testCase.getInputData(), MAX_DIAGNOSTIC_FIELD_BYTES, true),
                truncateUtf8(testCase.getExpectedOutput(), MAX_DIAGNOSTIC_FIELD_BYTES, true),
                truncateUtf8(actualOutput, MAX_DIAGNOSTIC_FIELD_BYTES, true),
                "Output did not match expected output on sample test case " + testCaseNumber + "."
        );
    }

    private SubmissionDiagnostics buildFailureDiagnostics(
            String finalStatus,
            TestCase testCase,
            int testCaseNumber,
            CodeExecutionResponse executionResponse
    ) {
        return switch (finalStatus) {
            case "COMPILATION_ERROR" -> new SubmissionDiagnostics(
                    null,
                    null,
                    truncateUtf8(executionResponse.getCompileOutput(), MAX_COMPILE_OUTPUT_BYTES, false),
                    null,
                    null,
                    null,
                    null,
                    "Compilation failed. Review the compiler output and try again."
            );
            case "RUNTIME_ERROR" -> {
                if (testCase.isHidden()) {
                    yield new SubmissionDiagnostics(
                            testCaseNumber,
                            true,
                            null,
                            null,
                            null,
                            null,
                            null,
                            "Runtime error on hidden test case " + testCaseNumber + "."
                    );
                }
                yield new SubmissionDiagnostics(
                        testCaseNumber,
                        false,
                        null,
                        truncateUtf8(executionResponse.getStderr(), MAX_DIAGNOSTIC_FIELD_BYTES, false),
                        null,
                        null,
                        null,
                        "Runtime error on sample test case " + testCaseNumber + "."
                );
            }
            case "TIME_LIMIT_EXCEEDED" -> new SubmissionDiagnostics(
                    testCaseNumber,
                    testCase.isHidden(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    testCase.isHidden()
                            ? "Time limit exceeded on hidden test case " + testCaseNumber + "."
                            : "Time limit exceeded on sample test case " + testCaseNumber + "."
            );
            default -> infrastructureDiagnostics(finalStatus);
        };
    }

    private SubmissionDiagnostics infrastructureDiagnostics(String finalStatus) {
        String message = switch (finalStatus) {
            case "SERVER_BUSY" -> "The code execution service is currently busy. Please wait a moment and try again.";
            case "MISSING_TOOLCHAIN" -> "The selected programming language runtime is currently unavailable.";
            default -> "The code execution service encountered an unexpected error. Please try again later.";
        };
        return new SubmissionDiagnostics(null, null, null, null, null, null, null, message);
    }

    private static String truncateUtf8(String value, int maxBytes, boolean preserveEmpty) {
        if (value == null) {
            return preserveEmpty ? "" : null;
        }
        if (value.isEmpty()) {
            return preserveEmpty ? "" : null;
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return value;
        }
        int end = maxBytes;
        while (end > 0 && (bytes[end] & 0xC0) == 0x80) {
            end--;
        }
        return new String(bytes, 0, end, StandardCharsets.UTF_8);
    }

    private record SubmissionDiagnostics(
            Integer failedTestCaseNumber,
            Boolean failedTestCaseIsHidden,
            String compileOutput,
            String stderr,
            String failedInput,
            String failedExpectedOutput,
            String failedActualOutput,
            String diagnosticMessage
    ) {
        private static final SubmissionDiagnostics NONE =
                new SubmissionDiagnostics(null, null, null, null, null, null, null, null);
    }
}
