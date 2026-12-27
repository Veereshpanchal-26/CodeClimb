package com.codearena.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ContestSubmitRequest(
        @NotNull(message = "Problem ID is required.")
        Long problemId,

        @NotBlank(message = "Programming language is required.")
        @Size(max = 32, message = "Programming language must not exceed 32 characters.")
        String language,

        @NotBlank(message = "Source code is required.")
        @Size(max = 65536, message = "Source code must not exceed 65536 characters.")
        String sourceCode
) {
}
