package com.codearena.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record ContestRequest(
        @NotBlank(message = "Contest title is required.")
        @Size(max = 160, message = "Contest title must not exceed 160 characters.")
        String title,

        @NotBlank(message = "Contest description is required.")
        @Size(max = 5000, message = "Contest description must not exceed 5000 characters.")
        String description,

        @Size(max = 4000, message = "Contest rules must not exceed 4000 characters.")
        String rules,

        @NotNull(message = "Contest start time is required.")
        Instant startTime,

        @NotNull(message = "Contest end time is required.")
        Instant endTime,

        @NotNull(message = "Contest duration is required.")
        @Min(value = 1, message = "Contest duration must be at least 1 minute.")
        @Max(value = 10080, message = "Contest duration must not exceed 7 days (10080 minutes).")
        Integer durationMinutes,

        @NotBlank(message = "Scoring mode is required (POINTS or BINARY).")
        String scoringMode,

        @Min(value = 0, message = "Penalty minutes cannot be negative.")
        @Max(value = 120, message = "Penalty minutes must not exceed 120.")
        Integer penaltyMinutes,

        @NotEmpty(message = "At least one problem must be selected for the contest.")
        @Valid
        List<ContestProblemItemRequest> problems
) {
    public record ContestProblemItemRequest(
            @NotNull(message = "Problem ID is required.")
            Long problemId,

            @NotNull(message = "Problem sort order is required.")
            @Min(value = 1, message = "Sort order must be at least 1.")
            Integer sortOrder,

            @NotNull(message = "Problem points value is required.")
            @Min(value = 1, message = "Points must be at least 1.")
            @Max(value = 10000, message = "Points must not exceed 10000.")
            Integer points
    ) {
    }
}
