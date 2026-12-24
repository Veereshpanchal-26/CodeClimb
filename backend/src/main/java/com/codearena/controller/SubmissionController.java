package com.codearena.controller;

import com.codearena.dto.SubmissionRequest;
import com.codearena.dto.SubmissionDetailResponse;
import com.codearena.dto.SubmissionHistoryResponse;
import com.codearena.dto.SubmissionResponse;
import com.codearena.service.SubmissionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/submissions")
public class SubmissionController {

    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping
    public ResponseEntity<List<SubmissionHistoryResponse>> getSubmissionHistory(Authentication authentication) {
        return ResponseEntity.ok(submissionService.getSubmissionHistory(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SubmissionDetailResponse> getSubmission(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(submissionService.getSubmission(id, authentication.getName()));
    }

    @PostMapping
    public ResponseEntity<SubmissionResponse> submit(
            @Valid @RequestBody SubmissionRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(submissionService.submit(request, authentication.getName()));
    }
}
