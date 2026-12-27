package com.codearena.dto;

import java.time.Instant;

public record ContestSubmitResponse(
        Long contestId,
        Long problemId,
        Integer pointsAwarded,
        Instant submittedAt,
        SubmissionResponse submission
) {
}
