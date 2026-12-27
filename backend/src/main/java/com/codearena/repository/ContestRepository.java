package com.codearena.repository;

import com.codearena.entity.Contest;
import com.codearena.entity.ContestAdminStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContestRepository extends JpaRepository<Contest, Long> {

    List<Contest> findAllByOrderByStartTimeDescIdDesc();

    List<Contest> findAllByAdminStatusNotOrderByStartTimeDescIdDesc(ContestAdminStatus excludedStatus);
}
