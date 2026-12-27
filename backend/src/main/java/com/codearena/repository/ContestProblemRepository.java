package com.codearena.repository;

import com.codearena.entity.ContestProblem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ContestProblemRepository extends JpaRepository<ContestProblem, Long> {

    List<ContestProblem> findAllByContestIdOrderBySortOrderAscIdAsc(Long contestId);

    Optional<ContestProblem> findByContestIdAndProblemId(Long contestId, Long problemId);

    /**
     * Executes an immediate bulk DELETE for all problems linked to a contest.
     * Flushes before executing so subsequent INSERTs into contest_problems never collide
     * with uk_contest_problems_contest_problem or uk_contest_problems_contest_order.
     */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ContestProblem cp WHERE cp.contestId = :contestId")
    void deleteAllByContestId(@Param("contestId") Long contestId);

    long countByContestId(Long contestId);
}
