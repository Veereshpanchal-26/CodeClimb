package com.codearena.controller;

import com.codearena.dto.RoadmapProgressSummaryResponse;
import com.codearena.dto.RoadmapResponse;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.RoadmapService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * RoadmapController
 *
 * Exposes the structured DSA Learning Roadmap and per-student progress endpoints.
 * Strictly requires ROLE_STUDENT and derives identity exclusively from SecurityContext.
 */
@RestController
@RequestMapping("/api/student/roadmap")
public class RoadmapController {

    private final RoadmapService roadmapService;

    public RoadmapController(RoadmapService roadmapService) {
        this.roadmapService = roadmapService;
    }

    @GetMapping
    public ResponseEntity<RoadmapResponse> getRoadmap(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(roadmapService.getRoadmap(authentication.getName()));
    }

    @GetMapping("/progress")
    public ResponseEntity<RoadmapProgressSummaryResponse> getProgressSummary(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(roadmapService.getProgressSummary(authentication.getName()));
    }

    @PostMapping("/steps/{stepId}/complete")
    public ResponseEntity<RoadmapResponse> markStepComplete(
            Authentication authentication,
            @PathVariable Long stepId
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(roadmapService.markStepComplete(authentication.getName(), stepId));
    }

    @DeleteMapping("/steps/{stepId}/complete")
    public ResponseEntity<RoadmapResponse> markStepIncomplete(
            Authentication authentication,
            @PathVariable Long stepId
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(roadmapService.markStepIncomplete(authentication.getName(), stepId));
    }

    @DeleteMapping("/progress")
    public ResponseEntity<RoadmapResponse> resetProgress(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(roadmapService.resetProgress(authentication.getName()));
    }

    private void requireStudent(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can access the learning roadmap.");
        }
    }
}
