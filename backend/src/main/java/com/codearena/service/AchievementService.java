package com.codearena.service;

import com.codearena.dto.AchievementDto;
import com.codearena.dto.AchievementSummaryResponse;
import com.codearena.dto.AchievementsResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.RoadmapStep;
import com.codearena.entity.StudentRoadmapProgress;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.RoadmapStepRepository;
import com.codearena.repository.StudentRoadmapProgressRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AchievementService
 *
 * Computes genuine student achievements and badges dynamically from existing database records:
 * - submissions (ACCEPTED distinct problems and completed activity dates for streaks)
 * - problems (difficulty and canonical ALLOWED_TOPICS metadata)
 * - roadmap_steps and student_roadmap_progress (real milestone/stage/full-roadmap completion)
 *
 * Zero duplicate database tables or migrations required; strictly ROLE_STUDENT scoped.
 */
@Service
public class AchievementService {

    public static final String CATEGORY_MILESTONES = "MILESTONES";
    public static final String CATEGORY_DIFFICULTY = "DIFFICULTY";
    public static final String CATEGORY_CONSISTENCY = "CONSISTENCY";
    public static final String CATEGORY_TOPICS = "TOPICS";
    public static final String CATEGORY_LEARNING = "LEARNING";

    public static final List<String> ORDERED_CATEGORIES = List.of(
            CATEGORY_MILESTONES,
            CATEGORY_DIFFICULTY,
            CATEGORY_CONSISTENCY,
            CATEGORY_TOPICS,
            CATEGORY_LEARNING
    );

    private static final int DEFAULT_ROADMAP_STEP_COUNT = 12;

    private static final Set<String> CANONICAL_TOPICS = new HashSet<>(Problem.ALLOWED_TOPICS);

    private final UserRepository userRepository;
    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;
    private final RoadmapStepRepository roadmapStepRepository;
    private final StudentRoadmapProgressRepository roadmapProgressRepository;

    public AchievementService(
            UserRepository userRepository,
            ProblemRepository problemRepository,
            SubmissionRepository submissionRepository,
            RoadmapStepRepository roadmapStepRepository,
            StudentRoadmapProgressRepository roadmapProgressRepository
    ) {
        this.userRepository = userRepository;
        this.problemRepository = problemRepository;
        this.submissionRepository = submissionRepository;
        this.roadmapStepRepository = roadmapStepRepository;
        this.roadmapProgressRepository = roadmapProgressRepository;
    }

    @Transactional(readOnly = true)
    public AchievementsResponse getAchievements(String username) {
        User student = findAuthorizedStudent(username);
        List<AchievementDto> achievements = evaluateAchievements(student.getId());

        List<AchievementDto> earned = new ArrayList<>();
        List<AchievementDto> locked = new ArrayList<>();
        for (AchievementDto dto : achievements) {
            if (dto.earned()) {
                earned.add(dto);
            } else {
                locked.add(dto);
            }
        }

        AchievementSummaryResponse summary = buildSummary(achievements);
        return new AchievementsResponse(summary, earned, locked, achievements);
    }

    @Transactional(readOnly = true)
    public AchievementSummaryResponse getSummary(String username) {
        User student = findAuthorizedStudent(username);
        return buildSummary(evaluateAchievements(student.getId()));
    }

    @Transactional(readOnly = true)
    public List<AchievementDto> getProgress(String username) {
        User student = findAuthorizedStudent(username);
        return evaluateAchievements(student.getId());
    }

    private List<AchievementDto> evaluateAchievements(Long studentId) {
        // 1. Load distinct solved problem IDs with earliest ACCEPTED timestamps (1 lightweight query)
        List<SolvedProblemRecord> solvedRecords = loadDistinctSolvedProblems(studentId);
        int totalSolved = solvedRecords.size();

        // 2. Load catalog problems (metadata only: difficulty & canonical topic)
        Map<Long, Problem> problemsById = new HashMap<>();
        List<Problem> allProblems = problemRepository.findAllByOrderByIdAsc();
        if (allProblems != null) {
            for (Problem problem : allProblems) {
                if (problem != null && problem.getId() != null) {
                    problemsById.put(problem.getId(), problem);
                }
            }
        }

        // Compute difficulty counts & earliest solve timestamp per difficulty,
        // and earliest solve timestamp per canonical topic.
        Map<ProblemDifficulty, Integer> solvedByDifficulty = new HashMap<>();
        Map<ProblemDifficulty, LocalDateTime> firstSolvedAtByDifficulty = new HashMap<>();
        Map<String, LocalDateTime> firstSolvedAtByTopic = new HashMap<>();

        for (SolvedProblemRecord solved : solvedRecords) {
            Problem problem = problemsById.get(solved.problemId());
            if (problem == null) {
                continue;
            }
            ProblemDifficulty difficulty = problem.getDifficulty();
            if (difficulty != null) {
                solvedByDifficulty.merge(difficulty, 1, Integer::sum);
                if (solved.firstAcceptedAt() != null) {
                    firstSolvedAtByDifficulty.merge(difficulty, solved.firstAcceptedAt(), AchievementService::earliest);
                }
            }
            String topic = problem.getTopic();
            if (topic != null && CANONICAL_TOPICS.contains(topic) && solved.firstAcceptedAt() != null) {
                firstSolvedAtByTopic.merge(topic, solved.firstAcceptedAt(), AchievementService::earliest);
            } else if (topic != null && CANONICAL_TOPICS.contains(topic)) {
                firstSolvedAtByTopic.putIfAbsent(topic, null);
            }
        }

        // Sorted chronological solve dates for milestone earnedAt derivation
        List<LocalDateTime> sortedSolveTimestamps = solvedRecords.stream()
                .map(SolvedProblemRecord::firstAcceptedAt)
                .filter(Objects::nonNull)
                .sorted()
                .toList();

        // Sorted chronological distinct-topic completion dates for topic badge earnedAt derivation
        int solvedTopicCount = firstSolvedAtByTopic.size();
        List<LocalDateTime> sortedTopicTimestamps = firstSolvedAtByTopic.values().stream()
                .filter(Objects::nonNull)
                .sorted()
                .toList();

        // 3. Load completed activity dates for streak badges (consistent with Activity Calendar)
        List<LocalDate> sortedActivityDates = loadSortedActivityDates(studentId);
        StreakMetrics streakMetrics = computeStreakMetrics(sortedActivityDates);

        // 4. Load roadmap steps and student progress
        List<RoadmapStep> roadmapSteps = roadmapStepRepository.findAllByOrderByStepOrderAsc();
        List<StudentRoadmapProgress> progressRows = roadmapProgressRepository.findAllByStudentId(studentId);
        RoadmapMetrics roadmapMetrics = computeRoadmapMetrics(roadmapSteps, progressRows);

        List<AchievementDto> badges = new ArrayList<>(17);

        // Category 1: Problem-solving milestones (5 badges)
        badges.add(buildMilestoneBadge("FIRST_SOLVE", "First Solve",
                "Solve your first coding problem with an Accepted verdict.",
                "🎯", totalSolved, 1, sortedSolveTimestamps));
        badges.add(buildMilestoneBadge("SOLVE_10", "10 Problems Solved",
                "Solve 10 unique coding problems with Accepted verdicts.",
                "🚀", totalSolved, 10, sortedSolveTimestamps));
        badges.add(buildMilestoneBadge("SOLVE_25", "25 Problems Solved",
                "Solve 25 unique coding problems across the catalog.",
                "🏆", totalSolved, 25, sortedSolveTimestamps));
        badges.add(buildMilestoneBadge("SOLVE_50", "50 Problems Solved",
                "Solve 50 unique coding problems as the bank expands.",
                "💎", totalSolved, 50, sortedSolveTimestamps));
        badges.add(buildMilestoneBadge("SOLVE_100", "100 Problems Solved",
                "Solve 100 unique coding problems to achieve mastery.",
                "👑", totalSolved, 100, sortedSolveTimestamps));

        // Category 2: Difficulty achievements (3 badges)
        badges.add(buildDifficultyBadge("EASY_SOLVER", "Easy Solver",
                "Solve at least 1 Easy difficulty problem.",
                "🌱",
                solvedByDifficulty.getOrDefault(ProblemDifficulty.EASY, 0),
                firstSolvedAtByDifficulty.get(ProblemDifficulty.EASY)));
        badges.add(buildDifficultyBadge("MEDIUM_SOLVER", "Medium Solver",
                "Solve at least 1 Medium difficulty problem.",
                "⚡",
                solvedByDifficulty.getOrDefault(ProblemDifficulty.MEDIUM, 0),
                firstSolvedAtByDifficulty.get(ProblemDifficulty.MEDIUM)));
        badges.add(buildDifficultyBadge("HARD_SOLVER", "Hard Solver",
                "Solve at least 1 Hard difficulty problem.",
                "🦾",
                solvedByDifficulty.getOrDefault(ProblemDifficulty.HARD, 0),
                firstSolvedAtByDifficulty.get(ProblemDifficulty.HARD)));

        // Category 3: Consistency achievements (3 badges, based on longest consecutive active days)
        badges.add(buildStreakBadge("STREAK_3", "3-Day Streak",
                "Submit completed solutions on 3 consecutive days.",
                "🔥", streakMetrics, 3));
        badges.add(buildStreakBadge("STREAK_7", "7-Day Streak",
                "Submit completed solutions on 7 consecutive days.",
                "🌟", streakMetrics, 7));
        badges.add(buildStreakBadge("STREAK_30", "30-Day Streak",
                "Submit completed solutions on 30 consecutive days.",
                "☀️", streakMetrics, 30));

        // Category 4: Topic achievements (3 badges, distinct canonical topics with >= 1 ACCEPTED solve)
        badges.add(buildTopicBadge("TOPICS_3", "Explore 3 Topics",
                "Solve at least 1 problem in 3 distinct DSA topics.",
                "🧭", solvedTopicCount, 3, sortedTopicTimestamps));
        badges.add(buildTopicBadge("TOPICS_5", "Explore 5 Topics",
                "Solve at least 1 problem in 5 distinct DSA topics.",
                "📚", solvedTopicCount, 5, sortedTopicTimestamps));
        badges.add(buildTopicBadge("TOPICS_12", "Explore All 12 Topics",
                "Solve at least 1 problem in all 12 canonical DSA topics.",
                "🎓", solvedTopicCount, Problem.ALLOWED_TOPICS.size(), sortedTopicTimestamps));

        // Category 5: Learning achievements (3 badges, real DSA Learning Roadmap progress)
        badges.add(buildAchievement(
                "ROADMAP_FIRST_MILESTONE",
                "First Roadmap Milestone",
                "Complete your first step in the DSA Learning Roadmap.",
                CATEGORY_LEARNING,
                "🗺️",
                roadmapMetrics.completedSteps(),
                1,
                roadmapMetrics.completedSteps() >= 1 ? roadmapMetrics.firstStepCompletedAt() : null
        ));
        badges.add(buildAchievement(
                "ROADMAP_STAGE_COMPLETE",
                "Complete a Roadmap Stage",
                "Complete every step in at least one DSA Learning Roadmap stage.",
                CATEGORY_LEARNING,
                "🏁",
                roadmapMetrics.completedStages(),
                1,
                roadmapMetrics.completedStages() >= 1 ? roadmapMetrics.firstStageCompletedAt() : null
        ));
        badges.add(buildAchievement(
                "ROADMAP_FULL_COMPLETE",
                "Complete the Full Roadmap",
                "Complete all steps across the entire DSA Learning Roadmap.",
                CATEGORY_LEARNING,
                "🎖️",
                roadmapMetrics.completedSteps(),
                roadmapMetrics.totalSteps(),
                roadmapMetrics.allStepsCompleted() ? roadmapMetrics.fullRoadmapCompletedAt() : null
        ));

        return badges;
    }

    private AchievementDto buildMilestoneBadge(
            String code,
            String title,
            String description,
            String icon,
            int totalSolved,
            int target,
            List<LocalDateTime> sortedSolveTimestamps
    ) {
        LocalDateTime earnedAt = totalSolved >= target && sortedSolveTimestamps.size() >= target
                ? sortedSolveTimestamps.get(target - 1)
                : null;
        return buildAchievement(code, title, description, CATEGORY_MILESTONES, icon, totalSolved, target, earnedAt);
    }

    private AchievementDto buildDifficultyBadge(
            String code,
            String title,
            String description,
            String icon,
            int solvedCount,
            LocalDateTime firstAcceptedAt
    ) {
        return buildAchievement(
                code,
                title,
                description,
                CATEGORY_DIFFICULTY,
                icon,
                solvedCount,
                1,
                solvedCount >= 1 ? firstAcceptedAt : null
        );
    }

    private AchievementDto buildStreakBadge(
            String code,
            String title,
            String description,
            String icon,
            StreakMetrics metrics,
            int target
    ) {
        LocalDate earnedDate = metrics.firstDateForTarget().get(target);
        LocalDateTime earnedAt = metrics.longestStreak() >= target && earnedDate != null
                ? earnedDate.atStartOfDay()
                : null;
        return buildAchievement(
                code,
                title,
                description,
                CATEGORY_CONSISTENCY,
                icon,
                metrics.longestStreak(),
                target,
                earnedAt
        );
    }

    private AchievementDto buildTopicBadge(
            String code,
            String title,
            String description,
            String icon,
            int solvedTopicCount,
            int target,
            List<LocalDateTime> sortedTopicTimestamps
    ) {
        LocalDateTime earnedAt = solvedTopicCount >= target && sortedTopicTimestamps.size() >= target
                ? sortedTopicTimestamps.get(target - 1)
                : null;
        return buildAchievement(code, title, description, CATEGORY_TOPICS, icon, solvedTopicCount, target, earnedAt);
    }

    private AchievementDto buildAchievement(
            String code,
            String title,
            String description,
            String category,
            String icon,
            int rawCurrent,
            int rawTarget,
            LocalDateTime earnedAt
    ) {
        int safeTarget = Math.max(1, rawTarget);
        int clampedCurrent = Math.max(0, Math.min(rawCurrent, safeTarget));
        boolean earned = rawCurrent >= safeTarget;
        int pct = earned ? 100 : (int) Math.round((clampedCurrent * 100.0) / safeTarget);
        pct = Math.max(0, Math.min(100, pct));
        return new AchievementDto(
                code,
                title,
                description,
                category,
                icon,
                earned,
                clampedCurrent,
                safeTarget,
                pct,
                earned ? earnedAt : null
        );
    }

    private AchievementSummaryResponse buildSummary(List<AchievementDto> achievements) {
        int total = achievements.size();
        int earned = 0;
        Map<String, Integer> earnedByCategory = new LinkedHashMap<>();
        for (String category : ORDERED_CATEGORIES) {
            earnedByCategory.put(category, 0);
        }
        for (AchievementDto dto : achievements) {
            if (dto.earned()) {
                earned++;
                earnedByCategory.merge(dto.category(), 1, Integer::sum);
            }
        }
        int locked = Math.max(0, total - earned);
        int completionPct = total == 0 ? 0 : (int) Math.round((earned * 100.0) / total);
        return new AchievementSummaryResponse(total, earned, locked, completionPct, earnedByCategory);
    }

    private List<SolvedProblemRecord> loadDistinctSolvedProblems(Long studentId) {
        List<Object[]> rows = submissionRepository.findFirstAcceptedSubmissionByProblemForUser(studentId);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        // Defensively deduplicate by problemId preserving earliest accepted timestamp
        Map<Long, LocalDateTime> earliestByProblem = new HashMap<>();
        for (Object[] row : rows) {
            if (row == null || row.length < 2 || row[0] == null) {
                continue;
            }
            Long problemId = toLong(row[0]);
            if (problemId == null) {
                continue;
            }
            LocalDateTime acceptedAt = toLocalDateTime(row[1]);
            if (!earliestByProblem.containsKey(problemId)) {
                earliestByProblem.put(problemId, acceptedAt);
            } else {
                LocalDateTime existing = earliestByProblem.get(problemId);
                if (acceptedAt != null && (existing == null || acceptedAt.isBefore(existing))) {
                    earliestByProblem.put(problemId, acceptedAt);
                }
            }
        }

        List<SolvedProblemRecord> records = new ArrayList<>(earliestByProblem.size());
        for (Map.Entry<Long, LocalDateTime> entry : earliestByProblem.entrySet()) {
            records.add(new SolvedProblemRecord(entry.getKey(), entry.getValue()));
        }
        records.sort(Comparator
                .comparing(SolvedProblemRecord::firstAcceptedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(SolvedProblemRecord::problemId));
        return records;
    }

    private List<LocalDate> loadSortedActivityDates(Long studentId) {
        List<Object> rawDates = submissionRepository.findDistinctCompletedActivityDatesByUserId(studentId);
        if (rawDates == null || rawDates.isEmpty()) {
            return List.of();
        }
        Set<LocalDate> uniqueDates = new HashSet<>();
        for (Object raw : rawDates) {
            LocalDate date = toLocalDate(raw);
            if (date != null) {
                uniqueDates.add(date);
            }
        }
        List<LocalDate> sorted = new ArrayList<>(uniqueDates);
        sorted.sort(Comparator.naturalOrder());
        return sorted;
    }

    static StreakMetrics computeStreakMetrics(List<LocalDate> sortedUniqueDates) {
        if (sortedUniqueDates == null || sortedUniqueDates.isEmpty()) {
            return new StreakMetrics(0, Map.of());
        }
        int longest = 1;
        int current = 1;
        Map<Integer, LocalDate> firstDateForTarget = new HashMap<>();
        int[] trackedTargets = {3, 7, 30};

        for (int i = 1; i < sortedUniqueDates.size(); i++) {
            LocalDate prev = sortedUniqueDates.get(i - 1);
            LocalDate next = sortedUniqueDates.get(i);
            if (prev.plusDays(1).equals(next)) {
                current++;
                if (current > longest) {
                    longest = current;
                }
                for (int target : trackedTargets) {
                    if (current >= target) {
                        firstDateForTarget.putIfAbsent(target, next);
                    }
                }
            } else if (!prev.equals(next)) {
                current = 1;
            }
        }
        return new StreakMetrics(longest, firstDateForTarget);
    }

    static RoadmapMetrics computeRoadmapMetrics(
            List<RoadmapStep> steps,
            List<StudentRoadmapProgress> progressRows
    ) {
        List<RoadmapStep> safeSteps = steps == null ? List.of() : steps;
        List<StudentRoadmapProgress> safeProgress = progressRows == null ? List.of() : progressRows;

        Map<Long, LocalDateTime> completedAtByStepId = new HashMap<>();
        for (StudentRoadmapProgress row : safeProgress) {
            if (row != null && row.getStepId() != null) {
                completedAtByStepId.putIfAbsent(row.getStepId(), row.getCompletedAt());
            }
        }

        if (safeSteps.isEmpty()) {
            return new RoadmapMetrics(DEFAULT_ROADMAP_STEP_COUNT, 0, 0, false, null, null, null);
        }

        Map<Integer, List<RoadmapStep>> stepsByStage = new LinkedHashMap<>();
        int completedSteps = 0;
        LocalDateTime firstStepAt = null;
        LocalDateTime latestStepAt = null;

        for (RoadmapStep step : safeSteps) {
            if (step == null || step.getId() == null) {
                continue;
            }
            stepsByStage.computeIfAbsent(step.getStageOrder(), ignored -> new ArrayList<>()).add(step);
            if (completedAtByStepId.containsKey(step.getId())) {
                completedSteps++;
                LocalDateTime completedAt = completedAtByStepId.get(step.getId());
                if (completedAt != null) {
                    firstStepAt = firstStepAt == null ? completedAt : earliest(firstStepAt, completedAt);
                    latestStepAt = latestStepAt == null ? completedAt : latest(latestStepAt, completedAt);
                }
            }
        }

        int totalSteps = safeSteps.size();
        int completedStages = 0;
        LocalDateTime firstStageCompletedAt = null;

        for (List<RoadmapStep> stageSteps : stepsByStage.values()) {
            if (stageSteps.isEmpty()) {
                continue;
            }
            boolean stageDone = true;
            LocalDateTime stageFinishedAt = null;
            for (RoadmapStep step : stageSteps) {
                if (!completedAtByStepId.containsKey(step.getId())) {
                    stageDone = false;
                    break;
                }
                LocalDateTime ts = completedAtByStepId.get(step.getId());
                if (ts != null) {
                    stageFinishedAt = stageFinishedAt == null ? ts : latest(stageFinishedAt, ts);
                }
            }
            if (stageDone) {
                completedStages++;
                if (stageFinishedAt != null) {
                    firstStageCompletedAt = firstStageCompletedAt == null
                            ? stageFinishedAt
                            : earliest(firstStageCompletedAt, stageFinishedAt);
                }
            }
        }

        boolean allCompleted = totalSteps > 0 && completedSteps >= totalSteps;
        return new RoadmapMetrics(
                totalSteps,
                completedSteps,
                completedStages,
                allCompleted,
                firstStepAt,
                firstStageCompletedAt,
                allCompleted ? latestStepAt : null
        );
    }

    private User findAuthorizedStudent(String username) {
        if (username == null || username.isBlank()) {
            throw new InvalidCredentialsException("Invalid authentication principal.");
        }
        User user = userRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Student account not found."));
        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new AccessDeniedException("Only authenticated students can access achievements.");
        }
        return user;
    }

    private static LocalDateTime earliest(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }

    private static LocalDateTime latest(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static Long toLong(Object raw) {
        if (raw instanceof Number n) {
            return n.longValue();
        }
        if (raw instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static LocalDateTime toLocalDateTime(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (raw instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (raw instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate().atStartOfDay();
        }
        if (raw instanceof LocalDate ld) {
            return ld.atStartOfDay();
        }
        return null;
    }

    private static LocalDate toLocalDate(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof LocalDate ld) {
            return ld;
        }
        if (raw instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        if (raw instanceof LocalDateTime ldt) {
            return ldt.toLocalDate();
        }
        if (raw instanceof Timestamp ts) {
            return ts.toLocalDateTime().toLocalDate();
        }
        if (raw instanceof String str && !str.isBlank()) {
            try {
                return LocalDate.parse(str.trim());
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    record SolvedProblemRecord(Long problemId, LocalDateTime firstAcceptedAt) {
    }

    record StreakMetrics(int longestStreak, Map<Integer, LocalDate> firstDateForTarget) {
    }

    record RoadmapMetrics(
            int totalSteps,
            int completedSteps,
            int completedStages,
            boolean allStepsCompleted,
            LocalDateTime firstStepCompletedAt,
            LocalDateTime firstStageCompletedAt,
            LocalDateTime fullRoadmapCompletedAt
    ) {
    }
}
