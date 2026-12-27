package com.codearena.dto;

import java.time.Instant;

public record ContestSummaryDto(
        Long id,
        String title,
        String description,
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
        Integer userScore,
        Integer userSolvedCount,
        Integer userRank,
        Instant serverTime
) {
}
