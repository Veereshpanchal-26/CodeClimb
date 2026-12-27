package com.codearena.repository;

import com.codearena.entity.StudentRoadmapProgress;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StudentRoadmapProgressRepository extends JpaRepository<StudentRoadmapProgress, Long> {

    List<StudentRoadmapProgress> findAllByStudentId(Long studentId);

    Optional<StudentRoadmapProgress> findByStudentIdAndStepId(Long studentId, Long stepId);

    long deleteByStudentIdAndStepId(Long studentId, Long stepId);

    long deleteAllByStudentId(Long studentId);
}
