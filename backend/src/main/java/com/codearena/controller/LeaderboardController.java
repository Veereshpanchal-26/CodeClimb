package com.codearena.controller;

import com.codearena.dto.LeaderboardMyRankResponse;
import com.codearena.dto.LeaderboardResponse;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.LeaderboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * LeaderboardController
 *
 * Exposes public-safe student ranking endpoints strictly to authenticated ROLE_STUDENT users.
 */
@RestController
@RequestMapping("/api/student/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public ResponseEntity<LeaderboardResponse> getLeaderboard(
            Authentication authentication,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(leaderboardService.getLeaderboard(authentication.getName(), page, size));
    }

    @GetMapping("/me")
    public ResponseEntity<LeaderboardMyRankResponse> getMyRank(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(leaderboardService.getMyRank(authentication.getName()));
    }

    private void requireStudent(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can view the student leaderboard.");
        }
    }
}
