package com.codearena.service;

import com.codearena.dto.LeaderboardEntryDto;
import com.codearena.dto.LeaderboardMyRankResponse;
import com.codearena.dto.LeaderboardResponse;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * LeaderboardService
 *
 * Computes deterministic, public-safe student rankings strictly from distinct ACCEPTED submissions.
 * Ranking criteria (highest to lowest):
 *   1. totalSolved DESC
 *   2. hardSolved DESC
 *   3. mediumSolved DESC
 *   4. easySolved DESC
 *   5. achievedAt ASC (earliest timestamp attaining the student's score; nulls last)
 *   6. userId ASC (strictly deterministic final tie-breaker)
 */
@Service
public class LeaderboardService {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    private static final Comparator<RankedCandidate> RANKING_COMPARATOR = Comparator
            .comparingLong(RankedCandidate::totalSolved).reversed()
            .thenComparing(Comparator.comparingLong(RankedCandidate::hardSolved).reversed())
            .thenComparing(Comparator.comparingLong(RankedCandidate::mediumSolved).reversed())
            .thenComparing(Comparator.comparingLong(RankedCandidate::easySolved).reversed())
            .thenComparing(RankedCandidate::achievedAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingLong(RankedCandidate::userId);

    private final UserRepository userRepository;
    private final SubmissionRepository submissionRepository;

    public LeaderboardService(UserRepository userRepository, SubmissionRepository submissionRepository) {
        this.userRepository = userRepository;
        this.submissionRepository = submissionRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String authenticatedUsername, int page, int size) {
        User currentStudent = requireStudent(authenticatedUsername);
        validatePagination(page, size);

        List<LeaderboardEntryDto> ranked = buildRankedEntries(currentStudent.getId());
        long totalStudents = ranked.size();
        int totalPages = totalStudents == 0 ? 0 : (int) Math.ceil((double) totalStudents / size);

        int fromIndex = page * size;
        List<LeaderboardEntryDto> pageEntries = fromIndex >= ranked.size()
                ? List.of()
                : ranked.subList(fromIndex, Math.min(fromIndex + size, ranked.size()));

        List<LeaderboardEntryDto> topThree = ranked.isEmpty()
                ? List.of()
                : ranked.subList(0, Math.min(3, ranked.size()));

        LeaderboardEntryDto myEntry = ranked.stream()
                .filter(LeaderboardEntryDto::isCurrentUser)
                .findFirst()
                .orElse(null);

        boolean hasPrevious = page > 0 && totalPages > 0;
        boolean hasNext = page + 1 < totalPages;

        return new LeaderboardResponse(
                List.copyOf(pageEntries),
                List.copyOf(topThree),
                myEntry,
                page,
                size,
                totalStudents,
                totalPages,
                hasNext,
                hasPrevious
        );
    }

    @Transactional(readOnly = true)
    public LeaderboardMyRankResponse getMyRank(String authenticatedUsername) {
        User currentStudent = requireStudent(authenticatedUsername);
        List<LeaderboardEntryDto> ranked = buildRankedEntries(currentStudent.getId());

        LeaderboardEntryDto myEntry = ranked.stream()
                .filter(LeaderboardEntryDto::isCurrentUser)
                .findFirst()
                .orElse(null);

        return new LeaderboardMyRankResponse(myEntry, ranked.size());
    }

    private List<LeaderboardEntryDto> buildRankedEntries(Long currentUserId) {
        List<Object[]> rawRows = submissionRepository.aggregateStudentLeaderboardRows();
        if (rawRows == null || rawRows.isEmpty()) {
            return List.of();
        }

        List<RankedCandidate> candidates = new ArrayList<>(rawRows.size());
        for (Object[] row : rawRows) {
            if (row == null || row.length < 9) {
                continue;
            }
            Long userId = toLong(row[0]);
            if (userId == null) {
                continue;
            }
            String fullName = row[1] instanceof String s ? s.trim() : "";
            String username = row[2] instanceof String s ? s.trim() : "";
            boolean hasPhoto = toNonNegativeLong(row[3]) > 0;
            long totalSolved = toNonNegativeLong(row[4]);
            long easySolved = toNonNegativeLong(row[5]);
            long mediumSolved = toNonNegativeLong(row[6]);
            long hardSolved = toNonNegativeLong(row[7]);
            LocalDateTime achievedAt = totalSolved > 0 ? toLocalDateTime(row[8]) : null;

            String displayName = !fullName.isEmpty()
                    ? fullName
                    : (!username.isEmpty() ? username : "Student");

            candidates.add(new RankedCandidate(
                    userId,
                    displayName,
                    computeInitials(displayName),
                    hasPhoto,
                    totalSolved,
                    easySolved,
                    mediumSolved,
                    hardSolved,
                    achievedAt
            ));
        }

        candidates.sort(RANKING_COMPARATOR);

        List<LeaderboardEntryDto> entries = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            RankedCandidate candidate = candidates.get(i);
            entries.add(new LeaderboardEntryDto(
                    i + 1,
                    candidate.displayName(),
                    candidate.initials(),
                    candidate.hasProfilePhoto(),
                    candidate.totalSolved(),
                    candidate.easySolved(),
                    candidate.mediumSolved(),
                    candidate.hardSolved(),
                    currentUserId.equals(candidate.userId())
            ));
        }
        return entries;
    }

    static String computeInitials(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return "S";
        }
        String[] parts = displayName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder(2);
        for (String part : parts) {
            if (!part.isEmpty()) {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (sb.length() == 2) {
                    break;
                }
            }
        }
        return sb.length() > 0 ? sb.toString() : "S";
    }

    private void validatePagination(int page, int size) {
        if (page < 0) {
            throw new ValidationException("Page index must be 0 or greater.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new ValidationException("Page size must be between 1 and " + MAX_SIZE + ".");
        }
    }

    private User requireStudent(String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidCredentialsException("Authentication is required to view the leaderboard.");
        }
        User student = userRepository.findByUsernameIgnoreCase(authenticatedUsername.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated student account was not found."));
        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new AccessDeniedException("Only authenticated students can view the student leaderboard.");
        }
        return student;
    }

    private Long toLong(Object raw) {
        if (raw instanceof Number n) {
            return n.longValue();
        }
        return null;
    }

    private long toNonNegativeLong(Object raw) {
        if (raw instanceof Number n) {
            return Math.max(0L, n.longValue());
        }
        return 0L;
    }

    private LocalDateTime toLocalDateTime(Object raw) {
        if (raw == null) return null;
        if (raw instanceof LocalDateTime ldt) return ldt;
        if (raw instanceof Timestamp ts) return ts.toLocalDateTime();
        return null;
    }

    private record RankedCandidate(
            long userId,
            String displayName,
            String initials,
            boolean hasProfilePhoto,
            long totalSolved,
            long easySolved,
            long mediumSolved,
            long hardSolved,
            LocalDateTime achievedAt
    ) {
    }
}
