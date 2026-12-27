package com.codearena.repository;

import com.codearena.entity.RoadmapStepPrerequisite;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoadmapStepPrerequisiteRepository
        extends JpaRepository<RoadmapStepPrerequisite, RoadmapStepPrerequisite.PrerequisiteId> {

    List<RoadmapStepPrerequisite> findAllByStepId(Long stepId);
}
