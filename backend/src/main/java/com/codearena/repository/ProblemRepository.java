package com.codearena.repository;

import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProblemRepository extends JpaRepository<Problem, Long> {

    List<Problem> findAllByOrderByIdAsc();

    /**
     * Counts the total number of problems matching the specified difficulty level.
     *
     * @param difficulty ProblemDifficulty enum (EASY, MEDIUM, HARD)
     * @return count of problems with that difficulty
     */
    long countByDifficulty(ProblemDifficulty difficulty);

    /**
     * Checks if a problem already exists with the specified title, ignoring case sensitivity.
     * 
     * @param title Problem title to check
     * @return true if a problem with this title exists, false otherwise
     */
    boolean existsByTitleIgnoreCase(String title);

    /**
     * Checks if another problem (excluding the given ID) already uses the specified title,
     * ignoring case sensitivity. Used to prevent duplicate titles during problem updates.
     * 
     * @param title Problem title to check
     * @param id Problem ID to exclude from the duplicate check
     * @return true if another problem has this title, false otherwise
     */
    boolean existsByTitleIgnoreCaseAndIdNot(String title, Long id);
}
