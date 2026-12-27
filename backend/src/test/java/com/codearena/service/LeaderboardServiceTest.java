package com.codearena.service;

import com.codearena.dto.LeaderboardMyRankResponse;
import com.codearena.dto.LeaderboardResponse;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaderboardServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @InjectMocks
    private LeaderboardService leaderboardService;

    private User alice;
    private User admin;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setUsername("alice_dev");
        alice.setRole("STUDENT");

        admin = new User();
        admin.setId(99L);
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
    }

    @Test
    @DisplayName("Ranks deterministically by total solved, hard/medium/easy, earliest achievement, then userId")
    void deterministicRankingAndTieBreaking() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(submissionRepository.aggregateStudentLeaderboardRows()).thenReturn(List.of(
                // 0 solved student (must sort last)
                row(10L, "Zero User", "zero", 0, 0, 0, 0, 0, Timestamp.valueOf("2026-01-01 00:00:00")),
                // 5 solved: 1 Hard, 2 Med, 2 Easy (later achievement)
                row(4L, "Diana Late", "diana", 1, 5, 2, 2, 1, Timestamp.valueOf("2026-12-20 12:00:00")),
                // 5 solved: 1 Hard, 2 Med, 2 Easy (same achievement timestamp as ID 2 -> higher ID ranks lower)
                row(3L, "Charlie Tie", "charlie", 0, 5, 2, 2, 1, Timestamp.valueOf("2026-12-10 10:00:00")),
                // 5 solved: 1 Hard, 2 Med, 2 Easy (earliest timestamp, lower ID -> ranks above Charlie & Diana)
                row(2L, "Bob Early", "bob", 1, 5, 2, 2, 1, Timestamp.valueOf("2026-12-10 10:00:00")),
                // 5 solved: 2 Hard, 1 Med, 2 Easy (hard mastery wins over Bob!)
                row(1L, "Alice Smith", "alice_dev", 1, 5, 2, 1, 2, Timestamp.valueOf("2026-12-25 18:00:00")),
                // 6 solved: highest total wins regardless of difficulty
                row(5L, "Eve Top", "eve", 0, 6, 6, 0, 0, Timestamp.valueOf("2026-12-27 09:00:00"))
        ));

        LeaderboardResponse res = leaderboardService.getLeaderboard("alice_dev", 0, 20);

        assertEquals(6L, res.getTotalStudents());
        assertEquals(1, res.getTotalPages());
        assertFalse(res.isHasNext());
        assertFalse(res.isHasPrevious());

        List<String> order = res.getEntries().stream().map(e -> e.getDisplayName()).toList();
        assertEquals(
                List.of("Eve Top", "Alice Smith", "Bob Early", "Charlie Tie", "Diana Late", "Zero User"),
                order
        );
        assertEquals(3, res.getTopThree().size());
        assertEquals("Eve Top", res.getTopThree().get(0).getDisplayName());
        assertEquals(1, res.getEntries().get(0).getRank());
        assertEquals(6, res.getEntries().get(5).getRank());

        assertNotNull(res.getCurrentStudent());
        assertEquals(2, res.getCurrentStudent().getRank());
        assertTrue(res.getCurrentStudent().isCurrentUser());
        assertEquals("AS", res.getCurrentStudent().getInitials());
        assertTrue(res.getEntries().get(1).isCurrentUser());
        assertFalse(res.getEntries().get(0).isCurrentUser());
    }

    @Test
    @DisplayName("Paginates accurately while preserving topThree and currentStudent summary")
    void paginationAndOutOfRangePage() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(submissionRepository.aggregateStudentLeaderboardRows()).thenReturn(List.of(
                row(1L, "Alice", "alice_dev", 0, 1, 1, 0, 0, LocalDateTime.of(2026, 12, 5, 10, 0)),
                row(2L, "Bob", "bob", 0, 4, 4, 0, 0, LocalDateTime.of(2026, 12, 1, 10, 0)),
                row(3L, "Cara", "cara", 0, 3, 3, 0, 0, LocalDateTime.of(2026, 12, 2, 10, 0)),
                row(4L, "Dan", "dan", 0, 2, 2, 0, 0, LocalDateTime.of(2026, 12, 3, 10, 0))
        ));

        LeaderboardResponse page1 = leaderboardService.getLeaderboard("alice_dev", 1, 2);
        assertEquals(1, page1.getPage());
        assertEquals(2, page1.getSize());
        assertEquals(4L, page1.getTotalStudents());
        assertEquals(2, page1.getTotalPages());
        assertTrue(page1.isHasPrevious());
        assertFalse(page1.isHasNext());
        assertEquals(List.of("Dan", "Alice"), page1.getEntries().stream().map(e -> e.getDisplayName()).toList());
        assertEquals(3, page1.getTopThree().size());
        assertEquals(4, page1.getCurrentStudent().getRank());

        LeaderboardResponse outOfRange = leaderboardService.getLeaderboard("alice_dev", 5, 2);
        assertTrue(outOfRange.getEntries().isEmpty());
        assertEquals(3, outOfRange.getTopThree().size());
        assertEquals(4, outOfRange.getCurrentStudent().getRank());
    }

    @Test
    @DisplayName("Handles empty leaderboard gracefully")
    void emptyLeaderboard() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(submissionRepository.aggregateStudentLeaderboardRows()).thenReturn(List.of());

        LeaderboardResponse res = leaderboardService.getLeaderboard("alice_dev", 0, 20);
        assertEquals(0L, res.getTotalStudents());
        assertEquals(0, res.getTotalPages());
        assertTrue(res.getEntries().isEmpty());
        assertTrue(res.getTopThree().isEmpty());
        assertNull(res.getCurrentStudent());
        assertFalse(res.isHasNext());
        assertFalse(res.isHasPrevious());

        LeaderboardMyRankResponse me = leaderboardService.getMyRank("alice_dev");
        assertEquals(0L, me.getTotalStudents());
        assertNull(me.getEntry());
    }

    @Test
    @DisplayName("Rejects invalid pagination parameters, blank auth, and ADMIN role")
    void rejectsInvalidPaginationAndUnauthorizedRoles() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));

        assertThrows(ValidationException.class, () -> leaderboardService.getLeaderboard("alice_dev", -1, 20));
        assertThrows(ValidationException.class, () -> leaderboardService.getLeaderboard("alice_dev", 0, 0));
        assertThrows(ValidationException.class, () -> leaderboardService.getLeaderboard("alice_dev", 0, 101));
        assertThrows(InvalidCredentialsException.class, () -> leaderboardService.getLeaderboard(" ", 0, 20));
        assertThrows(AccessDeniedException.class, () -> leaderboardService.getLeaderboard("admin_user", 0, 20));
        assertThrows(AccessDeniedException.class, () -> leaderboardService.getMyRank("admin_user"));
    }

    private Object[] row(
            long userId, String fullName, String username, int hasPhoto,
            long total, long easy, long medium, long hard, Object achievedAt
    ) {
        return new Object[] {userId, fullName, username, hasPhoto, total, easy, medium, hard, achievedAt};
    }
}
