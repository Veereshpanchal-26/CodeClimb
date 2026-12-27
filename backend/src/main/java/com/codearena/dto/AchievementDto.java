package com.codearena.dto;

import java.time.LocalDateTime;

/**
 * Public-safe representation of a single student achievement/badge.
 */
public record AchievementDto(
        String code,
        String title,
        String description,
        String category,
        String icon,
        boolean earned,
        int currentProgress,
        int target,
        int progressPercentage,
        LocalDateTime earnedAt
) {
}
