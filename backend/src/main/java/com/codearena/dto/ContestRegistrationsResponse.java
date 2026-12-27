package com.codearena.dto;

import java.util.List;

public record ContestRegistrationsResponse(
        Long contestId,
        String contestTitle,
        long totalRegistrations,
        long activeParticipants,
        long totalSubmissions,
        List<ContestRegistrationDto> registrations
) {
}
