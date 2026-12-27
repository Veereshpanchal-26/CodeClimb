package com.codearena.service;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.dto.SampleExecutionRequest;
import com.codearena.dto.SampleExecutionResponse;
import com.codearena.dto.SampleTestCaseResultDto;
import com.codearena.entity.TestCase;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.TestCaseRepository;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * SampleExecutionService
 *
 * Executes student code sequentially against a problem's visible sample test cases only.
 * Reuses CodeExecutionService verbatim (zero local execution fallback, zero DB writes).
 * Short-circuits immediately on COMPILE_ERROR, SERVER_BUSY, INTERNAL_ERROR, and TOOLCHAIN_MISSING.
 */
@Service
public class SampleExecutionService {

    private static final Logger log = LoggerFactory.getLogger(SampleExecutionService.class);
    private static final Pattern RUNTIME_MILLIS_PATTERN = Pattern.compile("^(\\d+) ms$");

    static final int MAX_COMPILE_OUTPUT_BYTES = 8 * 1024;
    static final int MAX_SAMPLE_FIELD_BYTES = 4 * 1024;

    static final String STATUS_PASSED = "PASSED";
    static final String STATUS_WRONG_ANSWER = "WRONG_ANSWER";
    static final String STATUS_COMPILE_ERROR = "COMPILE_ERROR";
    static final String STATUS_RUNTIME_ERROR = "RUNTIME_ERROR";
    static final String STATUS_TIME_LIMIT_EXCEEDED = "TIME_LIMIT_EXCEEDED";
    static final String STATUS_SERVER_BUSY = "SERVER_BUSY";
    static final String STATUS_INTERNAL_ERROR = "INTERNAL_ERROR";
    static final String STATUS_TOOLCHAIN_MISSING = "TOOLCHAIN_MISSING";
    static final String STATUS_NO_SAMPLES = "NO_SAMPLES";

    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;
    private final CodeExecutionService codeExecutionService;

    public SampleExecutionService(
            ProblemRepository problemRepository,
            TestCaseRepository testCaseRepository,
            CodeExecutionService codeExecutionService
    ) {
        this.problemRepository = problemRepository;
        this.testCaseRepository = testCaseRepository;
        this.codeExecutionService = codeExecutionService;
    }

    @Transactional(readOnly = true)
    public SampleExecutionResponse runSamples(Long problemId, SampleExecutionRequest request) {
        if (problemId == null || problemId <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
        if (request == null) {
            throw new ValidationException("Execution request is required.");
        }
        if (request.getLanguage() == null || request.getLanguage().isBlank()) {
            throw new ValidationException("Programming language is required.");
        }
        if (request.getSourceCode() == null || request.getSourceCode().isBlank()) {
            throw new ValidationException("Source code is required before running.");
        }

        problemRepository.findById(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));

        List<TestCase> samples = testCaseRepository.findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(problemId);
        if (samples.isEmpty()) {
            return new SampleExecutionResponse(
                    STATUS_NO_SAMPLES,
                    0,
                    0,
                    0,
                    null,
                    "No visible sample test cases are available for this problem.",
                    List.of()
            );
        }

        List<SampleTestCaseResultDto> results = new ArrayList<>(samples.size());
        int passedCount = 0;
        int evaluatedCount = 0;
        String firstFailureStatus = null;

        for (int i = 0; i < samples.size(); i++) {
            TestCase sample = samples.get(i);
            if (sample.isHidden()) {
                throw new IllegalStateException("Hidden test case must never be executed by runSamples.");
            }

            int caseNumber = i + 1;
            String stdin = sample.getInputData() != null ? sample.getInputData() : "";
            String expectedOutput = sample.getExpectedOutput() != null ? sample.getExpectedOutput() : "";
            String boundedInput = truncateUtf8(stdin, MAX_SAMPLE_FIELD_BYTES, true);
            String boundedExpected = truncateUtf8(expectedOutput, MAX_SAMPLE_FIELD_BYTES, true);

            CodeExecutionRequest execRequest = new CodeExecutionRequest();
            execRequest.setLanguage(request.getLanguage());
            execRequest.setSourceCode(request.getSourceCode());
            execRequest.setStdin(stdin);

            CodeExecutionResponse execResponse = codeExecutionService.execute(execRequest);
            evaluatedCount = caseNumber;

            if (execResponse == null) {
                log.warn("Sample execution for problem {} case {} returned no response.", problemId, caseNumber);
                results.add(new SampleTestCaseResultDto(
                        caseNumber, sample.getSortOrder(), STATUS_INTERNAL_ERROR, false,
                        boundedInput, boundedExpected, null, null, null, null
                ));
                return new SampleExecutionResponse(
                        STATUS_INTERNAL_ERROR,
                        passedCount,
                        samples.size(),
                        evaluatedCount,
                        null,
                        sanitizedInfrastructureMessage(STATUS_INTERNAL_ERROR),
                        results
                );
            }

            String rawStatus = execResponse.getStatus();
            Long timeMs = toNullableLong(parseRuntimeMillis(execResponse.getTime()));
            Long memoryKb = toSafeMemoryKb(execResponse.getMemory());

            if (CodeExecutionService.STATUS_SUCCESS.equals(rawStatus)) {
                String stdout = execResponse.getStdout() != null ? execResponse.getStdout() : "";
                boolean matched = normalizeOutput(stdout).equals(normalizeOutput(expectedOutput));
                if (matched) {
                    passedCount++;
                    results.add(new SampleTestCaseResultDto(
                            caseNumber, sample.getSortOrder(), STATUS_PASSED, true,
                            boundedInput, boundedExpected,
                            truncateUtf8(stdout, MAX_SAMPLE_FIELD_BYTES, true),
                            timeMs, memoryKb, null
                    ));
                } else {
                    if (firstFailureStatus == null) {
                        firstFailureStatus = STATUS_WRONG_ANSWER;
                    }
                    results.add(new SampleTestCaseResultDto(
                            caseNumber, sample.getSortOrder(), STATUS_WRONG_ANSWER, false,
                            boundedInput, boundedExpected,
                            truncateUtf8(stdout, MAX_SAMPLE_FIELD_BYTES, true),
                            timeMs, memoryKb, null
                    ));
                }
                continue;
            }

            if (CodeExecutionService.STATUS_COMPILE_ERROR.equals(rawStatus)) {
                results.add(new SampleTestCaseResultDto(
                        caseNumber, sample.getSortOrder(), STATUS_COMPILE_ERROR, false,
                        boundedInput, boundedExpected, null, null, null, null
                ));
                return new SampleExecutionResponse(
                        STATUS_COMPILE_ERROR,
                        passedCount,
                        samples.size(),
                        evaluatedCount,
                        truncateUtf8(execResponse.getCompileOutput(), MAX_COMPILE_OUTPUT_BYTES, false),
                        "Compilation failed. Review the compiler output and try again.",
                        results
                );
            }

            if (CodeExecutionService.STATUS_RUNTIME_ERROR.equals(rawStatus)) {
                if (firstFailureStatus == null) {
                    firstFailureStatus = STATUS_RUNTIME_ERROR;
                }
                results.add(new SampleTestCaseResultDto(
                        caseNumber, sample.getSortOrder(), STATUS_RUNTIME_ERROR, false,
                        boundedInput, boundedExpected,
                        truncateUtf8(execResponse.getStdout(), MAX_SAMPLE_FIELD_BYTES, true),
                        timeMs, memoryKb,
                        truncateUtf8(execResponse.getStderr(), MAX_SAMPLE_FIELD_BYTES, false)
                ));
                continue;
            }

            if (CodeExecutionService.STATUS_TIME_LIMIT_EXCEEDED.equals(rawStatus)) {
                if (firstFailureStatus == null) {
                    firstFailureStatus = STATUS_TIME_LIMIT_EXCEEDED;
                }
                results.add(new SampleTestCaseResultDto(
                        caseNumber, sample.getSortOrder(), STATUS_TIME_LIMIT_EXCEEDED, false,
                        boundedInput, boundedExpected, null, timeMs, memoryKb,
                        "Time limit exceeded."
                ));
                continue;
            }

            String infraStatus = mapInfrastructureStatus(rawStatus);
            if (STATUS_INTERNAL_ERROR.equals(infraStatus)) {
                log.warn("Sample execution for problem {} case {} received status {}.",
                        problemId, caseNumber, rawStatus);
            }
            results.add(new SampleTestCaseResultDto(
                    caseNumber, sample.getSortOrder(), infraStatus, false,
                    boundedInput, boundedExpected, null, null, null, null
            ));
            return new SampleExecutionResponse(
                    infraStatus,
                    passedCount,
                    samples.size(),
                    evaluatedCount,
                    null,
                    sanitizedInfrastructureMessage(infraStatus),
                    results
            );
        }

        String overallStatus = firstFailureStatus != null ? firstFailureStatus : STATUS_PASSED;
        return new SampleExecutionResponse(
                overallStatus,
                passedCount,
                samples.size(),
                evaluatedCount,
                null,
                null,
                results
        );
    }

    private static String mapInfrastructureStatus(String rawStatus) {
        if (CodeExecutionService.STATUS_SERVER_BUSY.equals(rawStatus)) {
            return STATUS_SERVER_BUSY;
        }
        if (CodeExecutionService.STATUS_TOOLCHAIN_MISSING.equals(rawStatus)) {
            return STATUS_TOOLCHAIN_MISSING;
        }
        return STATUS_INTERNAL_ERROR;
    }

    private static String sanitizedInfrastructureMessage(String status) {
        return switch (status) {
            case STATUS_SERVER_BUSY -> "The code execution service is currently busy. Please wait a moment and try again.";
            case STATUS_TOOLCHAIN_MISSING -> "The selected programming language runtime is currently unavailable.";
            default -> "The code execution service encountered an unexpected error. Please try again later.";
        };
    }

    static String normalizeOutput(String output) {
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
        return String.join("\n", Arrays.copyOf(lines, end));
    }

    private static OptionalLong parseRuntimeMillis(String time) {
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

    private static Long toNullableLong(OptionalLong optional) {
        return optional.isPresent() ? optional.getAsLong() : null;
    }

    private static Long toSafeMemoryKb(Integer memory) {
        return (memory != null && memory >= 0) ? memory.longValue() : null;
    }

    private static String truncateUtf8(String value, int maxBytes, boolean preserveEmpty) {
        if (value == null || value.isEmpty()) {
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
}
