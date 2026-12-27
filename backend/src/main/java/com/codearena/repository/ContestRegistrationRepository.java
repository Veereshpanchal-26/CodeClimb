package com.codearena.repository;

import com.codearena.entity.ContestRegistration;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContestRegistrationRepository extends JpaRepository<ContestRegistration, Long> {

    List<ContestRegistration> findAllByContestIdOrderByRegisteredAtAscIdAsc(Long contestId);

    List<ContestRegistration> findAllByStudentId(Long studentId);

    Optional<ContestRegistration> findByContestIdAndStudentId(Long contestId, Long studentId);

    boolean existsByContestIdAndStudentId(Long contestId, Long studentId);

    long countByContestId(Long contestId);

    void deleteByContestIdAndStudentId(Long contestId, Long studentId);
}
