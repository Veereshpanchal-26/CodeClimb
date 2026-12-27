package com.codearena.dto;

public record ContestProblemSummaryDto(
        Long problemId,
        Integer sortOrder,
        String title,
        String difficulty,
        String topic,
        Integer points,
        boolean solved,
        Integer attempts,
        Integer pointsEarned
) {
}
