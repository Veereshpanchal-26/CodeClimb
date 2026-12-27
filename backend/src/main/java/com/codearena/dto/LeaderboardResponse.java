package com.codearena.dto;

import java.util.List;

public class LeaderboardResponse {

    private final List<LeaderboardEntryDto> entries;
    private final List<LeaderboardEntryDto> topThree;
    private final LeaderboardEntryDto currentStudent;
    private final int page;
    private final int size;
    private final long totalStudents;
    private final int totalPages;
    private final boolean hasNext;
    private final boolean hasPrevious;

    public LeaderboardResponse(
            List<LeaderboardEntryDto> entries,
            List<LeaderboardEntryDto> topThree,
            LeaderboardEntryDto currentStudent,
            int page,
            int size,
            long totalStudents,
            int totalPages,
            boolean hasNext,
            boolean hasPrevious
    ) {
        this.entries = entries;
        this.topThree = topThree;
        this.currentStudent = currentStudent;
        this.page = page;
        this.size = size;
        this.totalStudents = totalStudents;
        this.totalPages = totalPages;
        this.hasNext = hasNext;
        this.hasPrevious = hasPrevious;
    }

    public List<LeaderboardEntryDto> getEntries() {
        return entries;
    }

    public List<LeaderboardEntryDto> getTopThree() {
        return topThree;
    }

    public LeaderboardEntryDto getCurrentStudent() {
        return currentStudent;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotalStudents() {
        return totalStudents;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public boolean isHasNext() {
        return hasNext;
    }

    public boolean isHasPrevious() {
        return hasPrevious;
    }
}
