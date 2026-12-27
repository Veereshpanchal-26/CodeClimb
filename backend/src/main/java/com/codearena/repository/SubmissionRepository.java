package com.codearena.repository;

import com.codearena.entity.Submission;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    /**
     * Retrieves a student's ordinary practice submission history, newest first.
     * Excludes contest submissions linked in contest_submissions so contests remain isolated.
     */
    @Query("""
            SELECT s FROM Submission s
            WHERE s.userId = :userId
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            ORDER BY s.submittedAt DESC, s.id DESC
            """)
    List<Submission> findAllByUserIdOrderBySubmittedAtDescIdDesc(@Param("userId") Long userId);

    List<Submission> findAllByProblemIdOrderBySubmittedAtDescIdDesc(Long problemId);

    boolean existsByProblemId(Long problemId);

    long countByProblemId(Long problemId);

    /**
     * Counts total ordinary practice submissions made by a student.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query("""
            SELECT COUNT(s) FROM Submission s
            WHERE s.userId = :userId
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            """)
    long countByUserId(@Param("userId") Long userId);

    /**
     * Counts ordinary practice submissions by user ID and verdict status.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query("""
            SELECT COUNT(s) FROM Submission s
            WHERE s.userId = :userId
              AND s.status = :status
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            """)
    long countByUserIdAndStatus(@Param("userId") Long userId, @Param("status") String status);

    /**
     * Counts distinct problems solved (verdict 'ACCEPTED') in ordinary practice by a student.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query("""
            SELECT COUNT(DISTINCT s.problemId) FROM Submission s
            WHERE s.userId = :userId
              AND s.status = 'ACCEPTED'
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            """)
    long countDistinctSolvedProblemIdsByUserId(@Param("userId") Long userId);

    /**
     * Retrieves distinct problem IDs solved in ordinary practice by a student.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query("""
            SELECT DISTINCT s.problemId FROM Submission s
            WHERE s.userId = :userId
              AND s.status = 'ACCEPTED'
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            """)
    List<Long> findDistinctSolvedProblemIdsByUserId(@Param("userId") Long userId);

    /**
     * Counts completed ordinary practice submissions that failed with error statuses
     * (excluding ACCEPTED, WRONG_ANSWER, and in-flight statuses PENDING, RUNNING).
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query("""
            SELECT COUNT(s) FROM Submission s
            WHERE s.userId = :userId
              AND s.status NOT IN ('ACCEPTED', 'WRONG_ANSWER', 'PENDING', 'RUNNING')
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            """)
    long countOtherErrorsByUserId(@Param("userId") Long userId);

    /**
     * Retrieves top 5 most recent ordinary practice submissions for a student.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query(
            value = """
                    SELECT s.*
                    FROM submissions s
                    WHERE s.user_id = :userId
                      AND NOT EXISTS (SELECT 1 FROM contest_submissions cs WHERE cs.submission_id = s.id)
                    ORDER BY s.submitted_at DESC, s.id DESC
                    LIMIT 5
                    """,
            nativeQuery = true
    )
    List<Submission> findTop5ByUserIdOrderBySubmittedAtDescIdDesc(@Param("userId") Long userId);

    /**
     * Retrieves ordinary practice submission timestamps for dashboard streak calculation.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query("""
            SELECT s.submittedAt FROM Submission s
            WHERE s.userId = :userId
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            ORDER BY s.submittedAt DESC
            """)
    List<LocalDateTime> findSubmissionDatesByUserId(@Param("userId") Long userId);

    /**
     * Retrieves lightweight (problemId, status) pairs for ordinary practice topic analytics.
     * Excludes contest submissions linked in contest_submissions and never loads sourceCode LOBs.
     */
    @Query("""
            SELECT s.problemId, s.status FROM Submission s
            WHERE s.userId = :userId
              AND NOT EXISTS (SELECT 1 FROM ContestSubmission cs WHERE cs.submissionId = s.id)
            """)
    List<Object[]> findProblemIdAndStatusByUserId(@Param("userId") Long userId);

    /**
     * Aggregates daily completed ordinary practice submission counts within [startInclusive, endExclusive).
     * Excludes transient PENDING/RUNNING statuses and contest submissions linked in contest_submissions.
     * Returns Object[] rows of [java.sql.Date activityDate, Number totalSubmissions, Number acceptedSubmissions].
     */
    @Query(
            value = """
                    SELECT DATE(s.submitted_at) AS activity_date,
                           COUNT(*) AS total_submissions,
                           SUM(CASE WHEN s.status = 'ACCEPTED' THEN 1 ELSE 0 END) AS accepted_submissions
                    FROM submissions s
                    WHERE s.user_id = :userId
                      AND s.submitted_at >= :startInclusive
                      AND s.submitted_at < :endExclusive
                      AND s.status NOT IN ('PENDING', 'RUNNING')
                      AND NOT EXISTS (SELECT 1 FROM contest_submissions cs WHERE cs.submission_id = s.id)
                    GROUP BY DATE(s.submitted_at)
                    ORDER BY activity_date ASC
                    """,
            nativeQuery = true
    )
    List<Object[]> aggregateDailyActivityByUserIdAndDateRange(
            @Param("userId") Long userId,
            @Param("startInclusive") LocalDateTime startInclusive,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    /**
     * Retrieves distinct calendar dates with completed ordinary practice submissions, ordered ascending.
     * Excludes contest submissions linked in contest_submissions.
     */
    @Query(
            value = """
                    SELECT DISTINCT DATE(s.submitted_at) AS activity_date
                    FROM submissions s
                    WHERE s.user_id = :userId
                      AND s.status NOT IN ('PENDING', 'RUNNING')
                      AND NOT EXISTS (SELECT 1 FROM contest_submissions cs WHERE cs.submission_id = s.id)
                    ORDER BY activity_date ASC
                    """,
            nativeQuery = true
    )
    List<Object> findDistinctCompletedActivityDatesByUserId(@Param("userId") Long userId);

    /**
     * Aggregates per-student distinct ACCEPTED practice solved counts broken down by difficulty
     * in a single query (excludes non-STUDENT roles, contest submissions, emails, passwords, and sourceCode).
     * Duplicate ACCEPTED submissions for the same problem are collapsed using MIN(submitted_at)
     * so re-submissions never inflate counts or alter tie-break achievement timestamps.
     *
     * Row columns:
     * [0] user_id, [1] full_name, [2] username, [3] has_photo,
     * [4] total_solved, [5] easy_solved, [6] medium_solved, [7] hard_solved, [8] achieved_at
     */
    @Query(
            value = """
                    SELECT u.id AS user_id,
                           u.full_name AS full_name,
                           u.username AS username,
                           CASE WHEN u.profile_photo_path IS NOT NULL AND u.profile_photo_path <> '' THEN 1 ELSE 0 END AS has_photo,
                           COUNT(solved.problem_id) AS total_solved,
                           SUM(CASE WHEN solved.difficulty = 'EASY' THEN 1 ELSE 0 END) AS easy_solved,
                           SUM(CASE WHEN solved.difficulty = 'MEDIUM' THEN 1 ELSE 0 END) AS medium_solved,
                           SUM(CASE WHEN solved.difficulty = 'HARD' THEN 1 ELSE 0 END) AS hard_solved,
                           MAX(solved.first_accepted_at) AS achieved_at
                    FROM users u
                    LEFT JOIN (
                        SELECT s.user_id,
                               s.problem_id,
                               p.difficulty,
                               MIN(s.submitted_at) AS first_accepted_at
                        FROM submissions s
                        JOIN problems p ON p.id = s.problem_id
                        WHERE s.status = 'ACCEPTED'
                          AND NOT EXISTS (SELECT 1 FROM contest_submissions cs WHERE cs.submission_id = s.id)
                        GROUP BY s.user_id, s.problem_id, p.difficulty
                    ) solved ON solved.user_id = u.id
                    WHERE UPPER(u.role) = 'STUDENT'
                    GROUP BY u.id, u.full_name, u.username, u.profile_photo_path
                    """,
            nativeQuery = true
    )
    List<Object[]> aggregateStudentLeaderboardRows();

    /**
     * Retrieves each distinct problem successfully solved (verdict 'ACCEPTED') in ordinary practice
     * along with its earliest ACCEPTED submission timestamp, ordered chronologically ascending.
     * Excludes non-ACCEPTED, in-flight, and contest submissions; never loads sourceCode LOBs.
     *
     * Row columns: [0] problem_id, [1] first_accepted_at
     */
    @Query(
            value = """
                    SELECT s.problem_id, MIN(s.submitted_at) AS first_accepted_at
                    FROM submissions s
                    WHERE s.user_id = :userId
                      AND s.status = 'ACCEPTED'
                      AND NOT EXISTS (SELECT 1 FROM contest_submissions cs WHERE cs.submission_id = s.id)
                    GROUP BY s.problem_id
                    ORDER BY first_accepted_at ASC, s.problem_id ASC
                    """,
            nativeQuery = true
    )
    List<Object[]> findFirstAcceptedSubmissionByProblemForUser(@Param("userId") Long userId);
}
