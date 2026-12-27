package com.codearena.dto;

import java.time.Instant;

public record ContestSubmissionDto(
        Long id,
        Long contestId,
        Long problemId,
        String problemTitle,
        Long submissionId,
        String verdict,
        Integer pointsAwarded,
        Instant submittedAt,
        String language,
        Integer passedTestCases,
        Integer totalTestCases,
        Long executionTimeMs,
        Long memoryKb
) {
}
