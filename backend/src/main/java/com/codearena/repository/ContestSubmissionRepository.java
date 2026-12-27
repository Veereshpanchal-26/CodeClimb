package com.codearena.repository;

import com.codearena.entity.ContestSubmission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContestSubmissionRepository extends JpaRepository<ContestSubmission, Long> {

    List<ContestSubmission> findAllByContestIdOrderBySubmittedAtAscIdAsc(Long contestId);

    List<ContestSubmission> findAllByContestIdAndStudentIdOrderBySubmittedAtDescIdDesc(Long contestId, Long studentId);

    Optional<ContestSubmission> findBySubmissionId(Long submissionId);

    long countByContestId(Long contestId);
}
