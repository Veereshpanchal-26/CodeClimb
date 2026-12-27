package com.codearena.dto;

import java.time.Instant;
import java.util.List;

public record ContestDetailDto(
        Long id,
        String title,
        String description,
        String rules,
        Instant startTime,
        Instant endTime,
        Integer durationMinutes,
        String scoringMode,
        Integer penaltyMinutes,
        String adminStatus,
        String status,
        int problemCount,
        long registrationCount,
        long submissionCount,
        boolean registered,
        boolean problemsVisible,
        boolean canSubmit,
        Integer userScore,
        Integer userSolvedCount,
        Integer userRank,
        Instant serverTime,
        List<ContestProblemSummaryDto> problems
) {
}
