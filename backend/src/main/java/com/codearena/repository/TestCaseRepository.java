package com.codearena.repository;

import com.codearena.entity.TestCase;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TestCaseRepository extends JpaRepository<TestCase, Long> {

    List<TestCase> findAllByProblemIdOrderBySortOrderAscIdAsc(Long problemId);

    List<TestCase> findAllByProblemIdAndHiddenFalseOrderBySortOrderAscIdAsc(Long problemId);

    List<TestCase> findAllByProblemIdAndHiddenTrueOrderBySortOrderAscIdAsc(Long problemId);

    Optional<TestCase> findByIdAndProblemId(Long id, Long problemId);

    boolean existsByProblemId(Long problemId);

    void deleteAllByProblemId(Long problemId);
}
