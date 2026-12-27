package com.codearena.controller;

import com.codearena.dto.ContestDetailDto;
import com.codearena.dto.ContestLeaderboardResponse;
import com.codearena.dto.ContestSubmissionDto;
import com.codearena.dto.ContestSubmitRequest;
import com.codearena.dto.ContestSubmitResponse;
import com.codearena.dto.ContestSummaryDto;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.ContestService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * StudentContestController
 *
 * Exposes student-facing coding contest discovery, registration, submissions, and leaderboard endpoints.
 * Strictly requires ROLE_STUDENT and derives identity exclusively from SecurityContext.
 */
@RestController
@RequestMapping("/api/student/contests")
public class StudentContestController {

    private final ContestService contestService;

    public StudentContestController(ContestService contestService) {
        this.contestService = contestService;
    }

    @GetMapping
    public ResponseEntity<List<ContestSummaryDto>> listContests(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.listStudentContests(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContestDetailDto> getContest(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.getStudentContestDetail(id, authentication.getName()));
    }

    @PostMapping("/{id}/register")
    public ResponseEntity<ContestDetailDto> register(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.registerForContest(id, authentication.getName()));
    }

    @DeleteMapping("/{id}/register")
    public ResponseEntity<ContestDetailDto> unregister(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.unregisterFromContest(id, authentication.getName()));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ContestSubmitResponse> submit(
            @PathVariable Long id,
            @Valid @RequestBody ContestSubmitRequest request,
            Authentication authentication
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.submitContestSolution(id, request, authentication.getName()));
    }

    @GetMapping("/{id}/submissions")
    public ResponseEntity<List<ContestSubmissionDto>> getMySubmissions(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.getMyContestSubmissions(id, authentication.getName()));
    }

    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<ContestLeaderboardResponse> getLeaderboard(
            @PathVariable Long id,
            Authentication authentication
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(contestService.getStudentLeaderboard(id, authentication.getName()));
    }

    private void requireStudent(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can participate in contests.");
        }
    }
}
