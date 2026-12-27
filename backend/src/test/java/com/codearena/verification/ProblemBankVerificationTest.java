package com.codearena.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.TestCase;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.TestCaseRepository;
import com.codearena.service.CodeExecutionService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * Opt-in automated verification runner for all 25 CodeClimb coding problems.
 *
 * Safety guarantees:
 * - Strictly opt-in via RUN_PROBLEM_BANK_VERIFY=true (skipped during normal Maven test runs).
 * - Flyway disabled in this test context so migrations can never be triggered.
 * - Does NOT inject or call SubmissionService, SubmissionRepository, or UserRepository;
 *   zero submission records are created, updated, or deleted.
 * - Read-only access to ProblemRepository and TestCaseRepository only.
 * - Never prints or writes test-case inputs, expected outputs, actual outputs,
 *   credentials, API keys, or JWTs.
 *
 * Supported system properties:
 * - verify.problems=7,11,13   (comma-separated problem IDs)
 * - verify.start=1            (inclusive minimum problem ID)
 * - verify.end=10             (inclusive maximum problem ID)
 * - verify.delayMs=500        (delay between test-case executions)
 * - verify.problemDelayMs=1500 (delay between problems)
 * - verify.maxRetries=2       (max retries on SERVER_BUSY / transient INTERNAL_ERROR)
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.show-sql=false",
        "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!"
})
@Tag("problem-bank-verify")
@EnabledIfEnvironmentVariable(named = "RUN_PROBLEM_BANK_VERIFY", matches = "true")
class ProblemBankVerificationTest {

    private static final String LANGUAGE_JAVA = "java";
    private static final long DEFAULT_DELAY_MS = 500L;
    private static final long DEFAULT_PROBLEM_DELAY_MS = 1500L;
    private static final int DEFAULT_MAX_RETRIES = 2;
    private static final long BASE_RETRY_BACKOFF_MS = 2000L;
    private static final Path REPORT_PATH = Path.of("target", "problem-bank-report.md");

    static final String STATUS_PASS = "PASS";
    static final String STATUS_FAIL = "FAIL";
    static final String STATUS_COULD_NOT_TEST = "COULD NOT TEST";
    static final String STATUS_SKIPPED = "SKIPPED";

    @Autowired
    ProblemRepository problemRepository;

    @Autowired
    TestCaseRepository testCaseRepository;

    @Autowired
    CodeExecutionService codeExecutionService;

    @Test
    void verifyProblemBank() throws IOException {
        Set<Long> selectedIds = parseProblemIdFilter(System.getProperty("verify.problems"));
        Long startId = parseOptionalLongProperty("verify.start");
        Long endId = parseOptionalLongProperty("verify.end");
        long delayMs = Math.max(0L, parseLongProperty("verify.delayMs", DEFAULT_DELAY_MS));
        long problemDelayMs = Math.max(0L, parseLongProperty("verify.problemDelayMs", DEFAULT_PROBLEM_DELAY_MS));
        int maxRetries = Math.max(0, parseIntProperty("verify.maxRetries", DEFAULT_MAX_RETRIES));

        List<Problem> allProblems = problemRepository.findAllByOrderByIdAsc();
        List<Problem> selectedProblems = allProblems.stream()
                .filter(problem -> matchesSelection(problem.getId(), selectedIds, startId, endId))
                .toList();

        List<ProblemResult> results = new ArrayList<>();
        int totalApiCalls = 0;

        for (int pIndex = 0; pIndex < selectedProblems.size(); pIndex++) {
            Problem problem = selectedProblems.get(pIndex);
            ProblemResult result = verifySingleProblem(problem, delayMs, maxRetries);
            results.add(result);
            totalApiCalls += result.apiCalls();

            System.out.printf("[P%02d] %-46s | %-6s | %d/%d passed | failed=%d | error=%d | %s%s%n",
                    problem.getId(),
                    problem.getTitle(),
                    problem.getDifficulty().getDisplayName(),
                    result.passed(),
                    result.total(),
                    result.failed(),
                    result.errors(),
                    result.status(),
                    result.notes().isEmpty() ? "" : " (" + result.notes() + ")");

            if (pIndex < selectedProblems.size() - 1 && problemDelayMs > 0 && result.apiCalls() > 0) {
                sleepQuietly(problemDelayMs);
            }
        }

        String markdownReport = buildMarkdownReport(results, selectedIds, startId, endId, delayMs, problemDelayMs,
                maxRetries, totalApiCalls);
        writeReport(markdownReport);

        System.out.println();
        System.out.println(markdownReport);
        System.out.println("Report saved to: " + REPORT_PATH.toAbsolutePath());

        long failedCount = results.stream().filter(r -> STATUS_FAIL.equals(r.status())).count();
        long errorCount = results.stream().filter(r -> STATUS_COULD_NOT_TEST.equals(r.status())).count();
        assertEquals(0L, failedCount + errorCount,
                "Problem bank verification completed with " + failedCount + " FAIL and " + errorCount
                        + " COULD NOT TEST problem(s). See " + REPORT_PATH.toAbsolutePath());
    }

    ProblemResult verifySingleProblem(Problem problem, long delayMs, int maxRetries) {
        Long problemId = problem.getId();
        String title = problem.getTitle();
        String difficulty = problem.getDifficulty().getDisplayName();

        Optional<String> solutionOpt = ReferenceSolutionRegistry.loadSolution(problemId);
        if (solutionOpt.isEmpty()) {
            return new ProblemResult(problemId, title, difficulty, 0, 0, 0, 0, STATUS_SKIPPED,
                    "Missing reference solution", 0);
        }

        List<TestCase> testCases = testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(problemId);
        if (testCases.isEmpty()) {
            return new ProblemResult(problemId, title, difficulty, 0, 0, 0, 0, STATUS_SKIPPED,
                    "No test cases configured", 0);
        }

        String sourceCode = solutionOpt.get();
        int total = testCases.size();
        int passed = 0;
        int failed = 0;
        int errors = 0;
        int apiCalls = 0;
        List<String> noteParts = new ArrayList<>();

        for (int i = 0; i < testCases.size(); i++) {
            TestCase testCase = testCases.get(i);
            String caseLabel = "case#" + testCase.getSortOrder() + (testCase.isHidden() ? "[H]" : "[S]");

            ExecutionAttempt attempt = executeWithRetry(sourceCode, testCase.getInputData(), maxRetries);
            apiCalls += attempt.attempts();

            if (attempt.response() == null) {
                errors++;
                noteParts.add(caseLabel + "=PROVIDER_ERROR");
            } else {
                String status = attempt.response().getStatus();
                if (CodeExecutionService.STATUS_SUCCESS.equals(status)) {
                    String actual = ReferenceSolutionRegistry.normalizeOutput(attempt.response().getStdout());
                    String expected = ReferenceSolutionRegistry.normalizeOutput(testCase.getExpectedOutput());
                    if (actual.equals(expected)) {
                        passed++;
                    } else {
                        failed++;
                        noteParts.add(caseLabel + "=WRONG_ANSWER");
                    }
                } else if (CodeExecutionService.STATUS_COMPILE_ERROR.equals(status)) {
                    failed++;
                    noteParts.add(caseLabel + "=COMPILE_ERROR (stopped remaining cases)");
                    break;
                } else if (CodeExecutionService.STATUS_RUNTIME_ERROR.equals(status)) {
                    failed++;
                    noteParts.add(caseLabel + "=RUNTIME_ERROR");
                } else if (CodeExecutionService.STATUS_TIME_LIMIT_EXCEEDED.equals(status)) {
                    failed++;
                    noteParts.add(caseLabel + "=TIME_LIMIT_EXCEEDED");
                } else if (CodeExecutionService.STATUS_SERVER_BUSY.equals(status)) {
                    errors++;
                    noteParts.add(caseLabel + "=SERVER_BUSY");
                } else if (CodeExecutionService.STATUS_TOOLCHAIN_MISSING.equals(status)) {
                    errors++;
                    noteParts.add(caseLabel + "=TOOLCHAIN_MISSING");
                } else {
                    errors++;
                    noteParts.add(caseLabel + "=INTERNAL_ERROR");
                }
            }

            if (i < testCases.size() - 1 && delayMs > 0) {
                sleepQuietly(delayMs);
            }
        }

        String overallStatus;
        if (failed > 0) {
            overallStatus = STATUS_FAIL;
        } else if (errors > 0) {
            overallStatus = STATUS_COULD_NOT_TEST;
        } else if (passed == total) {
            overallStatus = STATUS_PASS;
        } else {
            overallStatus = STATUS_COULD_NOT_TEST;
        }

        String notes = String.join("; ", noteParts);
        return new ProblemResult(problemId, title, difficulty, total, passed, failed, errors, overallStatus,
                notes, apiCalls);
    }

    private ExecutionAttempt executeWithRetry(String sourceCode, String stdin, int maxRetries) {
        int attempts = 0;
        CodeExecutionResponse lastResponse = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            attempts++;
            try {
                CodeExecutionRequest request = new CodeExecutionRequest();
                request.setLanguage(LANGUAGE_JAVA);
                request.setSourceCode(sourceCode);
                request.setStdin(stdin != null ? stdin : "");
                lastResponse = codeExecutionService.execute(request);
            } catch (RuntimeException ex) {
                lastResponse = null;
            }

            if (!isTransientFailure(lastResponse) || attempt == maxRetries) {
                break;
            }

            long backoffMs = BASE_RETRY_BACKOFF_MS * (attempt + 1L);
            sleepQuietly(backoffMs);
        }

        return new ExecutionAttempt(lastResponse, attempts);
    }

    private static boolean isTransientFailure(CodeExecutionResponse response) {
        if (response == null) {
            return true;
        }
        String status = response.getStatus();
        return CodeExecutionService.STATUS_SERVER_BUSY.equals(status)
                || CodeExecutionService.STATUS_INTERNAL_ERROR.equals(status);
    }

    private static boolean matchesSelection(Long id, Set<Long> selectedIds, Long startId, Long endId) {
        if (id == null) {
            return false;
        }
        if (!selectedIds.isEmpty()) {
            return selectedIds.contains(id);
        }
        if (startId != null && id < startId) {
            return false;
        }
        if (endId != null && id > endId) {
            return false;
        }
        return true;
    }

    private static Set<Long> parseProblemIdFilter(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::parseLong)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static Long parseOptionalLongProperty(String name) {
        String raw = System.getProperty(name);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return Long.parseLong(raw.trim());
    }

    private static long parseLongProperty(String name, long defaultValue) {
        String raw = System.getProperty(name);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        return Long.parseLong(raw.trim());
    }

    private static int parseIntProperty(String name, int defaultValue) {
        String raw = System.getProperty(name);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        return Integer.parseInt(raw.trim());
    }

    private static void sleepQuietly(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Verification runner interrupted during rate-limit delay.", ex);
        }
    }

    private static String buildMarkdownReport(
            List<ProblemResult> results,
            Set<Long> selectedIds,
            Long startId,
            Long endId,
            long delayMs,
            long problemDelayMs,
            int maxRetries,
            int totalApiCalls
    ) {
        StringBuilder sb = new StringBuilder();
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

        sb.append("# CodeClimb Problem Bank Verification Report\n\n");
        sb.append("- **Generated:** ").append(timestamp).append('\n');
        sb.append("- **Language:** Java\n");
        sb.append("- **Selection:** ")
                .append(!selectedIds.isEmpty() ? "IDs " + selectedIds
                        : (startId != null || endId != null)
                                ? "Range [" + (startId != null ? startId : "min") + ".." + (endId != null ? endId : "max") + "]"
                                : "All problems")
                .append('\n');
        sb.append("- **Throttle:** `delayMs=").append(delayMs)
                .append("`, `problemDelayMs=").append(problemDelayMs)
                .append("`, `maxRetries=").append(maxRetries).append("`\n");
        sb.append("- **External API calls attempted:** ").append(totalApiCalls).append('\n');
        sb.append("- **Hidden test data:** Redacted (never logged or written)\n\n");

        sb.append("| ID | Title | Difficulty | Total | Passed | Failed | Errors | Status | Notes |\n");
        sb.append("|---:|---|---|---:|---:|---:|---:|:---:|---|\n");
        for (ProblemResult r : results) {
            sb.append("| ").append(r.id())
                    .append(" | ").append(escapePipe(r.title()))
                    .append(" | ").append(r.difficulty())
                    .append(" | ").append(r.total())
                    .append(" | ").append(r.passed())
                    .append(" | ").append(r.failed())
                    .append(" | ").append(r.errors())
                    .append(" | ").append(r.status())
                    .append(" | ").append(escapePipe(r.notes()))
                    .append(" |\n");
        }

        long passProblems = results.stream().filter(r -> STATUS_PASS.equals(r.status())).count();
        long failProblems = results.stream().filter(r -> STATUS_FAIL.equals(r.status())).count();
        long couldNotTestProblems = results.stream().filter(r -> STATUS_COULD_NOT_TEST.equals(r.status())).count();
        long skippedProblems = results.stream().filter(r -> STATUS_SKIPPED.equals(r.status())).count();
        int totalCases = results.stream().mapToInt(ProblemResult::total).sum();
        int passedCases = results.stream().mapToInt(ProblemResult::passed).sum();
        int failedCases = results.stream().mapToInt(ProblemResult::failed).sum();
        int errorCases = results.stream().mapToInt(ProblemResult::errors).sum();

        sb.append("\n## Final Summary\n\n");
        sb.append("| Metric | Count |\n");
        sb.append("|---|---:|\n");
        sb.append("| Problems selected | ").append(results.size()).append(" |\n");
        sb.append("| PASS | ").append(passProblems).append(" |\n");
        sb.append("| FAIL | ").append(failProblems).append(" |\n");
        sb.append("| COULD NOT TEST | ").append(couldNotTestProblems).append(" |\n");
        sb.append("| SKIPPED | ").append(skippedProblems).append(" |\n");
        sb.append("| Total test cases | ").append(totalCases).append(" |\n");
        sb.append("| Cases passed | ").append(passedCases).append(" |\n");
        sb.append("| Cases failed | ").append(failedCases).append(" |\n");
        sb.append("| Cases errored | ").append(errorCases).append(" |\n");
        sb.append("| API calls attempted | ").append(totalApiCalls).append(" |\n");

        return sb.toString();
    }

    private static void writeReport(String content) throws IOException {
        Path parent = REPORT_PATH.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(REPORT_PATH, content, StandardCharsets.UTF_8);
    }

    private static String escapePipe(String text) {
        return text == null ? "" : text.replace("|", "\\|");
    }

    private record ExecutionAttempt(CodeExecutionResponse response, int attempts) {
    }

    record ProblemResult(
            Long id,
            String title,
            String difficulty,
            int total,
            int passed,
            int failed,
            int errors,
            String status,
            String notes,
            int apiCalls
    ) {
    }
}
