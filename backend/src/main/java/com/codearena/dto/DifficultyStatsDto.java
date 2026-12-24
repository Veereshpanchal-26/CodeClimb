package com.codearena.dto;

/**
 * DifficultyStatsDto
 *
 * Represents difficulty-wise problem breakdown for student dashboard.
 * Tracks solved distinct problems against total available problems per difficulty tier.
 */
public class DifficultyStatsDto {

    private long easySolved;
    private long totalEasy;
    private long mediumSolved;
    private long totalMedium;
    private long hardSolved;
    private long totalHard;

    public DifficultyStatsDto() {
    }

    public DifficultyStatsDto(long easySolved, long totalEasy, long mediumSolved, long totalMedium, long hardSolved, long totalHard) {
        this.easySolved = easySolved;
        this.totalEasy = totalEasy;
        this.mediumSolved = mediumSolved;
        this.totalMedium = totalMedium;
        this.hardSolved = hardSolved;
        this.totalHard = totalHard;
    }

    public long getEasySolved() {
        return easySolved;
    }

    public void setEasySolved(long easySolved) {
        this.easySolved = easySolved;
    }

    public long getTotalEasy() {
        return totalEasy;
    }

    public void setTotalEasy(long totalEasy) {
        this.totalEasy = totalEasy;
    }

    public long getMediumSolved() {
        return mediumSolved;
    }

    public void setMediumSolved(long mediumSolved) {
        this.mediumSolved = mediumSolved;
    }

    public long getTotalMedium() {
        return totalMedium;
    }

    public void setTotalMedium(long totalMedium) {
        this.totalMedium = totalMedium;
    }

    public long getHardSolved() {
        return hardSolved;
    }

    public void setHardSolved(long hardSolved) {
        this.hardSolved = hardSolved;
    }

    public long getTotalHard() {
        return totalHard;
    }

    public void setTotalHard(long totalHard) {
        this.totalHard = totalHard;
    }
}
