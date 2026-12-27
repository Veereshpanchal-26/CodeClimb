package com.codearena.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "roadmap_step_prerequisites")
@IdClass(RoadmapStepPrerequisite.PrerequisiteId.class)
public class RoadmapStepPrerequisite {

    @Id
    @Column(name = "step_id", nullable = false)
    private Long stepId;

    @Id
    @Column(name = "prerequisite_step_id", nullable = false)
    private Long prerequisiteStepId;

    public RoadmapStepPrerequisite() {
    }

    public RoadmapStepPrerequisite(Long stepId, Long prerequisiteStepId) {
        this.stepId = stepId;
        this.prerequisiteStepId = prerequisiteStepId;
    }

    public Long getStepId() {
        return stepId;
    }

    public void setStepId(Long stepId) {
        this.stepId = stepId;
    }

    public Long getPrerequisiteStepId() {
        return prerequisiteStepId;
    }

    public void setPrerequisiteStepId(Long prerequisiteStepId) {
        this.prerequisiteStepId = prerequisiteStepId;
    }

    public static class PrerequisiteId implements Serializable {
        private Long stepId;
        private Long prerequisiteStepId;

        public PrerequisiteId() {
        }

        public PrerequisiteId(Long stepId, Long prerequisiteStepId) {
            this.stepId = stepId;
            this.prerequisiteStepId = prerequisiteStepId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PrerequisiteId that)) return false;
            return Objects.equals(stepId, that.stepId)
                    && Objects.equals(prerequisiteStepId, that.prerequisiteStepId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(stepId, prerequisiteStepId);
        }
    }
}
