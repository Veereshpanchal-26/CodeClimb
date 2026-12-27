package com.codearena.controller;

import com.codearena.dto.ProblemResponse;
import com.codearena.dto.SampleExecutionRequest;
import com.codearena.dto.SampleExecutionResponse;
import com.codearena.dto.SampleTestCaseResponse;
import com.codearena.service.ProblemService;
import com.codearena.service.SampleExecutionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems")
public class ProblemController {

    private final ProblemService problemService;
    private final SampleExecutionService sampleExecutionService;

    public ProblemController(
            ProblemService problemService,
            SampleExecutionService sampleExecutionService
    ) {
        this.problemService = problemService;
        this.sampleExecutionService = sampleExecutionService;
    }

    @GetMapping
    public ResponseEntity<List<ProblemResponse>> getAllProblems() {
        return ResponseEntity.ok(problemService.getAllProblems());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProblemResponse> getProblemById(@PathVariable Long id) {
        return ResponseEntity.ok(problemService.getProblemById(id));
    }

    @GetMapping("/{id}/samples")
    public ResponseEntity<List<SampleTestCaseResponse>> getSampleTestCases(@PathVariable Long id) {
        return ResponseEntity.ok(problemService.getSampleTestCases(id));
    }

    @PostMapping("/{id}/run-samples")
    public ResponseEntity<SampleExecutionResponse> runSampleTestCases(
            @PathVariable Long id,
            @Valid @RequestBody SampleExecutionRequest request
    ) {
        return ResponseEntity.ok(sampleExecutionService.runSamples(id, request));
    }
}
