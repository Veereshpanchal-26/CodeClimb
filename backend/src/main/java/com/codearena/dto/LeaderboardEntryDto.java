package com.codearena.dto;

/**
 * Public-safe student leaderboard row.
 * Intentionally excludes email addresses, password hashes, JWTs, internal filesystem paths,
 * and private profile data.
 */
public class LeaderboardEntryDto {

    private final int rank;
    private final String displayName;
    private final String initials;
    private final boolean hasProfilePhoto;
    private final long totalSolved;
    private final long easySolved;
    private final long mediumSolved;
    private final long hardSolved;
    private final boolean currentUser;

    public LeaderboardEntryDto(
            int rank,
            String displayName,
            String initials,
            boolean hasProfilePhoto,
            long totalSolved,
            long easySolved,
            long mediumSolved,
            long hardSolved,
            boolean currentUser
    ) {
        this.rank = rank;
        this.displayName = displayName;
        this.initials = initials;
        this.hasProfilePhoto = hasProfilePhoto;
        this.totalSolved = totalSolved;
        this.easySolved = easySolved;
        this.mediumSolved = mediumSolved;
        this.hardSolved = hardSolved;
        this.currentUser = currentUser;
    }

    public int getRank() {
        return rank;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getInitials() {
        return initials;
    }

    public boolean isHasProfilePhoto() {
        return hasProfilePhoto;
    }

    public long getTotalSolved() {
        return totalSolved;
    }

    public long getEasySolved() {
        return easySolved;
    }

    public long getMediumSolved() {
        return mediumSolved;
    }

    public long getHardSolved() {
        return hardSolved;
    }

    public boolean isCurrentUser() {
        return currentUser;
    }
}
