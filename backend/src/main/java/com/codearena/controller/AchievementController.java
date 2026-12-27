package com.codearena.controller;

import com.codearena.dto.AchievementDto;
import com.codearena.dto.AchievementSummaryResponse;
import com.codearena.dto.AchievementsResponse;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.AchievementService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AchievementController
 *
 * Exposes read-only student achievement and badge progress endpoints.
 * Strictly requires ROLE_STUDENT and derives identity exclusively from SecurityContext.
 */
@RestController
@RequestMapping("/api/student/achievements")
public class AchievementController {

    private final AchievementService achievementService;

    public AchievementController(AchievementService achievementService) {
        this.achievementService = achievementService;
    }

    @GetMapping
    public ResponseEntity<AchievementsResponse> getAchievements(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(achievementService.getAchievements(authentication.getName()));
    }

    @GetMapping("/summary")
    public ResponseEntity<AchievementSummaryResponse> getSummary(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(achievementService.getSummary(authentication.getName()));
    }

    @GetMapping("/progress")
    public ResponseEntity<List<AchievementDto>> getProgress(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(achievementService.getProgress(authentication.getName()));
    }

    private void requireStudent(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can access achievements.");
        }
    }
}
