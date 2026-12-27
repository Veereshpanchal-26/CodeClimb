package com.codearena.repository;

import com.codearena.entity.StudentBookmark;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StudentBookmarkRepository extends JpaRepository<StudentBookmark, Long> {

    List<StudentBookmark> findAllByStudentIdOrderByCreatedAtDescIdDesc(Long studentId);

    Optional<StudentBookmark> findByStudentIdAndProblemId(Long studentId, Long problemId);

    boolean existsByStudentIdAndProblemId(Long studentId, Long problemId);

    long deleteByStudentIdAndProblemId(Long studentId, Long problemId);
}
