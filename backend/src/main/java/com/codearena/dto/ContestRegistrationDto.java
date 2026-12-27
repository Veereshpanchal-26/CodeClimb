package com.codearena.dto;

import java.time.Instant;

public record ContestRegistrationDto(
        Long id,
        Long contestId,
        String username,
        String fullName,
        Instant registeredAt
) {
}
