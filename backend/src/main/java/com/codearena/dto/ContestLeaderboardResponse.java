package com.codearena.dto;

import java.time.Instant;
import java.util.List;

public record ContestLeaderboardResponse(
        Long contestId,
        String contestTitle,
        String status,
        String scoringMode,
        Integer penaltyMinutes,
        int totalProblems,
        long totalParticipants,
        Instant serverTime,
        List<ContestLeaderboardEntryDto> entries
) {
}
