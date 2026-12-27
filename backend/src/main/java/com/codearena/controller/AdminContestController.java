package com.codearena.controller;

import com.codearena.dto.ContestDetailDto;
import com.codearena.dto.ContestLeaderboardResponse;
import com.codearena.dto.ContestRegistrationsResponse;
import com.codearena.dto.ContestRequest;
import com.codearena.dto.ContestSummaryDto;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.ContestService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AdminContestController
 *
 * Exposes administrative coding contest CRUD, lifecycle controls, registrations, and leaderboards.
 * Strictly requires ROLE_ADMIN (enforced at both SecurityConfig and controller layers).
 */
@RestController
@RequestMapping("/api/admin/contests")
public class AdminContestController {

    private final ContestService contestService;

    public AdminContestController(ContestService contestService) {
        this.contestService = contestService;
    }

    @GetMapping
    public ResponseEntity<List<ContestSummaryDto>> listContests(Authentication authentication) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.listAdminContests(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContestDetailDto> getContest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.getAdminContestDetail(id, authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<ContestDetailDto> createContest(
            @Valid @RequestBody ContestRequest request,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        ContestDetailDto created = contestService.createContest(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ContestDetailDto> updateContest(
            @PathVariable Long id,
            @Valid @RequestBody ContestRequest request,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.updateContest(id, request, authentication.getName()));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ContestDetailDto> publishContest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.publishContest(id, authentication.getName()));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ContestDetailDto> cancelContest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.cancelContest(id, authentication.getName()));
    }

    @GetMapping("/{id}/registrations")
    public ResponseEntity<ContestRegistrationsResponse> getRegistrations(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.getAdminRegistrations(id, authentication.getName()));
    }

    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<ContestLeaderboardResponse> getLeaderboard(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireAdmin(authentication);
        return ResponseEntity.ok(contestService.getAdminLeaderboard(id, authentication.getName()));
    }

    private void requireAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (!isAdmin) {
            throw new AccessDeniedException("Only authenticated administrators can manage contests.");
        }
    }
}
