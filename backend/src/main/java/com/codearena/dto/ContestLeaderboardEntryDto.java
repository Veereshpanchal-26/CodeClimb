package com.codearena.dto;

import java.time.Instant;
import java.util.List;

public record ContestLeaderboardEntryDto(
        int rank,
        String username,
        String fullName,
        int score,
        int solvedCount,
        int totalProblems,
        long penaltyMinutes,
        int submissionsCount,
        Instant lastAcceptedAt,
        boolean currentUser,
        List<ProblemResultDto> problemResults
) {
    public record ProblemResultDto(
            Long problemId,
            Integer sortOrder,
            boolean solved,
            int pointsEarned,
            int wrongAttempts,
            Instant firstAcceptedAt
    ) {
    }
}
