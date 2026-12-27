package com.codearena.service;

import com.codearena.dto.ActivityCalendarResponse;
import com.codearena.dto.ActivityDayDto;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentActivityCalendarTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProfilePhotoStorageService profilePhotoStorageService;
    @Mock
    private ProblemRepository problemRepository;
    @Mock
    private SubmissionRepository submissionRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private StudentService studentService;

    @Test
    @DisplayName("Aggregates daily activity, calculates levels 0-4, and summarizes selected year accurately")
    void aggregatesActivityAndLevels() {
        when(submissionRepository.aggregateDailyActivityByUserIdAndDateRange(eq(1L), any(), any()))
                .thenReturn(List.of(
                        new Object[] {Date.valueOf("2026-01-05"), 1L, 0L},
                        new Object[] {Date.valueOf("2026-01-06"), 3L, 2L},
                        new Object[] {Date.valueOf("2026-01-07"), 5L, 4L},
                        new Object[] {Date.valueOf("2026-01-08"), 9L, 7L}
                ));
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L))
                .thenReturn(List.of(
                        Date.valueOf("2026-01-05"),
                        Date.valueOf("2026-01-06"),
                        Date.valueOf("2026-01-07"),
                        Date.valueOf("2026-01-08")
                ));

        ActivityCalendarResponse res = studentService.buildActivityCalendar(1L, 2026, LocalDate.of(2026, 1, 9));

        assertEquals(2026, res.getYear());
        assertEquals(365, res.getDays().size());
        assertEquals(18L, res.getTotalSubmissions());
        assertEquals(13L, res.getAcceptedSubmissions());
        assertEquals(4, res.getTotalActiveDays());
        assertEquals(4, res.getCurrentStreak());
        assertEquals(4, res.getLongestStreak());
        assertEquals(LocalDate.of(2026, 1, 8), res.getLastActivityDate());

        ActivityDayDto d5 = res.getDays().get(4);
        ActivityDayDto d6 = res.getDays().get(5);
        ActivityDayDto d7 = res.getDays().get(6);
        ActivityDayDto d8 = res.getDays().get(7);
        assertEquals(1, d5.getActivityLevel());
        assertEquals(2, d6.getActivityLevel());
        assertEquals(3, d7.getActivityLevel());
        assertEquals(4, d8.getActivityLevel());
        assertEquals(0, res.getDays().get(0).getActivityLevel());
        assertFalse(res.getDays().get(0).isActive());
    }

    @Test
    @DisplayName("Handles leap year (366 days including Feb 29) and cross-year streaks cleanly")
    void handlesLeapYearAndCrossYearStreaks() {
        when(submissionRepository.aggregateDailyActivityByUserIdAndDateRange(eq(1L), any(), any()))
                .thenReturn(List.<Object[]>of(
                        new Object[] {Date.valueOf("2024-02-28"), 2L, 1L},
                        new Object[] {Date.valueOf("2024-02-29"), 1L, 1L},
                        new Object[] {Date.valueOf("2024-03-01"), 1L, 0L}
                ));
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L))
                .thenReturn(List.of(
                        Date.valueOf("2024-02-28"),
                        Date.valueOf("2024-02-29"),
                        Date.valueOf("2024-03-01"),
                        Date.valueOf("2025-12-30"),
                        Date.valueOf("2025-12-31"),
                        Date.valueOf("2026-01-01"),
                        Date.valueOf("2026-01-02")
                ));

        ActivityCalendarResponse leap = studentService.buildActivityCalendar(1L, 2024, LocalDate.of(2026, 1, 2));

        assertEquals(366, leap.getDays().size());
        assertTrue(leap.getDays().stream().anyMatch(d -> d.getDate().equals(LocalDate.of(2024, 2, 29)) && d.isActive()));
        assertEquals(3, leap.getTotalActiveDays());
        assertEquals(4L, leap.getTotalSubmissions());
        assertEquals(2L, leap.getAcceptedSubmissions());
        // Cross-year streak 2025-12-30..2026-01-02
        assertEquals(4, leap.getLongestStreak());
        assertEquals(4, leap.getCurrentStreak());
        assertEquals(List.of(2026, 2025, 2024), leap.getAvailableYears());
    }

    @Test
    @DisplayName("Handles empty activity with zero totals, zero streaks, and null lastActivityDate")
    void handlesEmptyActivity() {
        when(submissionRepository.aggregateDailyActivityByUserIdAndDateRange(eq(2L), any(), any()))
                .thenReturn(List.of());
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(2L))
                .thenReturn(List.of());

        ActivityCalendarResponse empty = studentService.buildActivityCalendar(2L, null, LocalDate.of(2026, 12, 27));

        assertEquals(2026, empty.getYear());
        assertEquals(365, empty.getDays().size());
        assertEquals(0L, empty.getTotalSubmissions());
        assertEquals(0L, empty.getAcceptedSubmissions());
        assertEquals(0, empty.getTotalActiveDays());
        assertEquals(0, empty.getCurrentStreak());
        assertEquals(0, empty.getLongestStreak());
        assertNull(empty.getLastActivityDate());
        assertEquals(List.of(2026), empty.getAvailableYears());
    }

    @Test
    @DisplayName("Rejects out-of-range years with ValidationException")
    void rejectsInvalidYears() {
        assertThrows(ValidationException.class,
                () -> studentService.buildActivityCalendar(1L, 2019, LocalDate.of(2026, 12, 27)));
        assertThrows(ValidationException.class,
                () -> studentService.buildActivityCalendar(1L, 2027, LocalDate.of(2026, 12, 27)));
    }
}
