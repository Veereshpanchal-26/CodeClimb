package com.codearena.dto;

public class LeaderboardMyRankResponse {

    private final LeaderboardEntryDto entry;
    private final long totalStudents;

    public LeaderboardMyRankResponse(LeaderboardEntryDto entry, long totalStudents) {
        this.entry = entry;
        this.totalStudents = totalStudents;
    }

    public LeaderboardEntryDto getEntry() {
        return entry;
    }

    public long getTotalStudents() {
        return totalStudents;
    }
}
