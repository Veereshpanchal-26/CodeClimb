package com.codearena.repository;

import com.codearena.entity.RoadmapStep;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoadmapStepRepository extends JpaRepository<RoadmapStep, Long> {

    List<RoadmapStep> findAllByOrderByStepOrderAsc();
}
