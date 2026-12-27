package com.codearena.repository;

import com.codearena.entity.StudentProblemNote;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StudentProblemNoteRepository extends JpaRepository<StudentProblemNote, Long> {

    List<StudentProblemNote> findAllByStudentIdOrderByUpdatedAtDescIdDesc(Long studentId);

    Optional<StudentProblemNote> findByStudentIdAndProblemId(Long studentId, Long problemId);

    long deleteByStudentIdAndProblemId(Long studentId, Long problemId);
}
