package com.learningpal.dto;

import java.util.List;

/**
 * Class-scoped assessment leaderboard payload (Top 10 + current student's rank entry).
 */
public record AssessmentLeaderboardDto(
        Long classId,
        Long assessmentId,
        String assessmentTitle,
        boolean showLeaderboard,
        boolean resultsReleased,
        int totalRanked,
        List<LeaderboardEntryDto> topEntries,
        LeaderboardEntryDto currentUserEntry
) {}
