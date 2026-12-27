package com.codearena.service;

import com.codearena.dto.RoadmapPrerequisiteDto;
import com.codearena.dto.RoadmapProblemDto;
import com.codearena.dto.RoadmapProgressSummaryResponse;
import com.codearena.dto.RoadmapResponse;
import com.codearena.dto.RoadmapStageResponse;
import com.codearena.dto.RoadmapStepResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.RoadmapStep;
import com.codearena.entity.RoadmapStepPrerequisite;
import com.codearena.entity.StudentRoadmapProgress;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.RoadmapStepNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.RoadmapStepPrerequisiteRepository;
import com.codearena.repository.RoadmapStepRepository;
import com.codearena.repository.StudentRoadmapProgressRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoadmapService {

    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_NOT_STARTED = "NOT_STARTED";
    public static final String STATUS_LOCKED = "LOCKED";

    private final UserRepository userRepository;
    private final RoadmapStepRepository stepRepository;
    private final RoadmapStepPrerequisiteRepository prerequisiteRepository;
    private final StudentRoadmapProgressRepository progressRepository;
    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;

    public RoadmapService(
            UserRepository userRepository,
            RoadmapStepRepository stepRepository,
            RoadmapStepPrerequisiteRepository prerequisiteRepository,
            StudentRoadmapProgressRepository progressRepository,
            ProblemRepository problemRepository,
            SubmissionRepository submissionRepository
    ) {
        this.userRepository = userRepository;
        this.stepRepository = stepRepository;
        this.prerequisiteRepository = prerequisiteRepository;
        this.progressRepository = progressRepository;
        this.problemRepository = problemRepository;
        this.submissionRepository = submissionRepository;
    }

    @Transactional(readOnly = true)
    public RoadmapResponse getRoadmap(String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        return buildRoadmapForStudent(student.getId());
    }

    @Transactional(readOnly = true)
    public RoadmapProgressSummaryResponse getProgressSummary(String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        return buildRoadmapForStudent(student.getId()).getSummary();
    }

    @Transactional
    public RoadmapResponse markStepComplete(String authenticatedUsername, Long stepId) {
        User student = requireStudent(authenticatedUsername);
        requireValidStepId(stepId);

        RoadmapStep step = stepRepository.findById(stepId)
                .orElseThrow(() -> new RoadmapStepNotFoundException(stepId));

        if (progressRepository.findByStudentIdAndStepId(student.getId(), step.getId()).isPresent()) {
            return buildRoadmapForStudent(student.getId());
        }

        List<RoadmapStepPrerequisite> prerequisites = prerequisiteRepository.findAllByStepId(step.getId());
        if (!prerequisites.isEmpty()) {
            Set<Long> completedStepIds = progressRepository.findAllByStudentId(student.getId()).stream()
                    .map(StudentRoadmapProgress::getStepId)
                    .collect(Collectors.toSet());

            List<Long> missingIds = prerequisites.stream()
                    .map(RoadmapStepPrerequisite::getPrerequisiteStepId)
                    .filter(prereqId -> !completedStepIds.contains(prereqId))
                    .toList();

            if (!missingIds.isEmpty()) {
                String missingTitles = stepRepository.findAllById(missingIds).stream()
                        .sorted(Comparator.comparingInt(RoadmapStep::getStepOrder))
                        .map(RoadmapStep::getTopic)
                        .collect(Collectors.joining(", "));
                String detail = missingTitles.isBlank() ? "all prerequisite steps" : missingTitles;
                throw new ValidationException(
                        "Complete prerequisite topic(s) first before marking " + step.getTopic() + " complete: " + detail + "."
                );
            }
        }

        try {
            progressRepository.saveAndFlush(new StudentRoadmapProgress(student.getId(), step.getId()));
        } catch (DataIntegrityViolationException ex) {
            if (progressRepository.findByStudentIdAndStepId(student.getId(), step.getId()).isEmpty()) {
                throw ex;
            }
        }

        return buildRoadmapForStudent(student.getId());
    }

    @Transactional
    public RoadmapResponse markStepIncomplete(String authenticatedUsername, Long stepId) {
        User student = requireStudent(authenticatedUsername);
        requireValidStepId(stepId);

        if (!stepRepository.existsById(stepId)) {
            throw new RoadmapStepNotFoundException(stepId);
        }
        progressRepository.deleteByStudentIdAndStepId(student.getId(), stepId);
        return buildRoadmapForStudent(student.getId());
    }

    @Transactional
    public RoadmapResponse resetProgress(String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        progressRepository.deleteAllByStudentId(student.getId());
        return buildRoadmapForStudent(student.getId());
    }

    private RoadmapResponse buildRoadmapForStudent(Long studentId) {
        List<RoadmapStep> orderedSteps = stepRepository.findAllByOrderByStepOrderAsc();
        if (orderedSteps.isEmpty()) {
            RoadmapProgressSummaryResponse emptySummary = new RoadmapProgressSummaryResponse(
                    0, 0, 0, 0, 0, 0.0, List.of(), null
            );
            return new RoadmapResponse(emptySummary, List.of());
        }

        Map<Long, RoadmapStep> stepsById = orderedSteps.stream()
                .collect(Collectors.toMap(RoadmapStep::getId, step -> step));

        Map<Long, List<Long>> prereqIdsByStepId = new HashMap<>();
        for (RoadmapStepPrerequisite edge : prerequisiteRepository.findAll()) {
            prereqIdsByStepId
                    .computeIfAbsent(edge.getStepId(), ignored -> new ArrayList<>())
                    .add(edge.getPrerequisiteStepId());
        }

        Map<Long, LocalDateTime> completedAtByStepId = new HashMap<>();
        for (StudentRoadmapProgress progress : progressRepository.findAllByStudentId(studentId)) {
            completedAtByStepId.put(progress.getStepId(), progress.getCompletedAt());
        }

        List<Problem> allProblems = problemRepository.findAllByOrderByIdAsc();
        Map<String, List<Problem>> problemsByTopicLower = new HashMap<>();
        for (Problem problem : allProblems) {
            String topic = (problem.getTopic() != null && !problem.getTopic().isBlank())
                    ? problem.getTopic()
                    : Problem.DEFAULT_TOPIC;
            problemsByTopicLower
                    .computeIfAbsent(topic.trim().toLowerCase(Locale.ROOT), ignored -> new ArrayList<>())
                    .add(problem);
        }

        Set<Long> solvedProblemIds = new HashSet<>(submissionRepository.findDistinctSolvedProblemIdsByUserId(studentId));

        int completedCount = 0;
        int inProgressCount = 0;
        int lockedCount = 0;
        List<Long> completedStepIds = new ArrayList<>();
        Long nextRecommendedStepId = null;

        Map<Integer, List<RoadmapStepResponse>> stepsByStageOrder = new LinkedHashMap<>();
        Map<Integer, String> stageTitleByOrder = new LinkedHashMap<>();

        for (RoadmapStep step : orderedSteps) {
            boolean completed = completedAtByStepId.containsKey(step.getId());
            LocalDateTime completedAt = completedAtByStepId.get(step.getId());

            List<RoadmapPrerequisiteDto> prereqDtos = prereqIdsByStepId
                    .getOrDefault(step.getId(), List.of()).stream()
                    .map(stepsById::get)
                    .filter(prereqStep -> prereqStep != null)
                    .sorted(Comparator.comparingInt(RoadmapStep::getStepOrder))
                    .map(prereqStep -> new RoadmapPrerequisiteDto(
                            prereqStep.getId(),
                            prereqStep.getTopic(),
                            prereqStep.getTitle(),
                            completedAtByStepId.containsKey(prereqStep.getId())
                    ))
                    .toList();

            boolean unlocked = prereqDtos.stream().allMatch(RoadmapPrerequisiteDto::isCompleted);

            String topicKey = step.getTopic().trim().toLowerCase(Locale.ROOT);
            List<RoadmapProblemDto> problemDtos = problemsByTopicLower
                    .getOrDefault(topicKey, List.of()).stream()
                    .map(problem -> new RoadmapProblemDto(
                            problem.getId(),
                            problem.getTitle(),
                            problem.getDifficulty() != null ? problem.getDifficulty().getDisplayName() : null,
                            solvedProblemIds.contains(problem.getId())
                    ))
                    .toList();

            int solvedInTopic = (int) problemDtos.stream().filter(RoadmapProblemDto::isSolved).count();

            String status;
            if (completed) {
                status = STATUS_COMPLETED;
                completedCount++;
                completedStepIds.add(step.getId());
            } else if (!unlocked) {
                status = STATUS_LOCKED;
                lockedCount++;
            } else if (solvedInTopic > 0) {
                status = STATUS_IN_PROGRESS;
                inProgressCount++;
            } else {
                status = STATUS_NOT_STARTED;
            }

            if (!completed && unlocked && nextRecommendedStepId == null) {
                nextRecommendedStepId = step.getId();
            }

            RoadmapStepResponse stepResponse = new RoadmapStepResponse(
                    step.getId(),
                    step.getStepOrder(),
                    step.getStageOrder(),
                    step.getStageTitle(),
                    step.getTopic(),
                    step.getTitle(),
                    step.getDescription(),
                    step.getDifficultyStage(),
                    status,
                    unlocked,
                    completed,
                    completedAt,
                    solvedInTopic,
                    problemDtos.size(),
                    prereqDtos,
                    problemDtos
            );

            stageTitleByOrder.putIfAbsent(step.getStageOrder(), step.getStageTitle());
            stepsByStageOrder
                    .computeIfAbsent(step.getStageOrder(), ignored -> new ArrayList<>())
                    .add(stepResponse);
        }

        List<RoadmapStageResponse> stages = new ArrayList<>();
        for (Map.Entry<Integer, List<RoadmapStepResponse>> entry : stepsByStageOrder.entrySet()) {
            int stageOrder = entry.getKey();
            List<RoadmapStepResponse> stageSteps = entry.getValue();
            int stageCompleted = (int) stageSteps.stream().filter(RoadmapStepResponse::isCompleted).count();
            stages.add(new RoadmapStageResponse(
                    stageOrder,
                    stageTitleByOrder.get(stageOrder),
                    stageCompleted,
                    stageSteps.size(),
                    stageSteps
            ));
        }

        int totalSteps = orderedSteps.size();
        int remainingSteps = totalSteps - completedCount;
        double percentage = totalSteps > 0
                ? BigDecimal.valueOf((completedCount * 100.0) / totalSteps)
                        .setScale(1, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;

        RoadmapProgressSummaryResponse summary = new RoadmapProgressSummaryResponse(
                totalSteps,
                completedCount,
                inProgressCount,
                remainingSteps,
                lockedCount,
                percentage,
                completedStepIds,
                nextRecommendedStepId
        );
        return new RoadmapResponse(summary, stages);
    }

    private User requireStudent(String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidCredentialsException("Authentication is required to access the learning roadmap.");
        }
        User student = userRepository.findByUsernameIgnoreCase(authenticatedUsername.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated student account was not found."));
        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new AccessDeniedException("Only authenticated students can access the learning roadmap.");
        }
        return student;
    }

    private void requireValidStepId(Long stepId) {
        if (stepId == null || stepId <= 0) {
            throw new ValidationException("Roadmap step ID must be a positive integer.");
        }
    }
}
