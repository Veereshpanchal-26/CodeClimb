package com.codearena.dto;

import java.util.Map;

/**
 * Summary counts for the authenticated student's achievement progress.
 */
public record AchievementSummaryResponse(
        int totalBadges,
        int earnedBadges,
        int lockedBadges,
        int completionPercentage,
        Map<String, Integer> earnedByCategory
) {
}
