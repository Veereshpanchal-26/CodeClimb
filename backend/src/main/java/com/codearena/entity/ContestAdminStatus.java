package com.codearena.entity;

/**
 * Administrative persistence state for a contest.
 * Effective lifecycle status (DRAFT, UPCOMING, ONGOING, COMPLETED, CANCELLED)
 * is derived deterministically from adminStatus, startTime, endTime, and UTC now.
 */
public enum ContestAdminStatus {
    DRAFT,
    PUBLISHED,
    CANCELLED
}
