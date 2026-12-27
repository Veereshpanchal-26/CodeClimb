package com.codearena.dto;

import java.util.List;

/**
 * Complete student achievements response combining summary counts and earned/locked badge lists.
 */
public record AchievementsResponse(
        AchievementSummaryResponse summary,
        List<AchievementDto> earned,
        List<AchievementDto> locked,
        List<AchievementDto> achievements
) {
}
