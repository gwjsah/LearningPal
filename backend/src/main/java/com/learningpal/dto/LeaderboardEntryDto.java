package com.learningpal.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/**
 * Ranked student entry on a class-scoped assessment leaderboard.
 * Uses distinct record shapes so student responses physically omit fullName everywhere
 * and omit all Pal fields outside ranks 1-3 (no null Pal properties serialized).
 */
public sealed interface LeaderboardEntryDto
        permits LeaderboardEntryDto.PodiumEntry, LeaderboardEntryDto.RowEntry, LeaderboardEntryDto.TeacherEntry {

    int rank();
    String displayName();
    double score();
    double maxScore();
    double percentage();
    long durationSeconds();
    Instant submittedAt();
    boolean currentUser();

    /**
     * Student-facing entry for ranks 1-3: short displayName + Pal customization, never fullName.
     */
    record PodiumEntry(
            int rank,
            String displayName,
            String palName,
            String palStyle,
            String palColor,
            String palAccessory,
            double score,
            double maxScore,
            double percentage,
            long durationSeconds,
            Instant submittedAt,
            boolean currentUser
    ) implements LeaderboardEntryDto {}

    /**
     * Student-facing entry for ranks 4+: short displayName only, no fullName and no Pal fields.
     */
    record RowEntry(
            int rank,
            String displayName,
            double score,
            double maxScore,
            double percentage,
            long durationSeconds,
            Instant submittedAt,
            boolean currentUser
    ) implements LeaderboardEntryDto {}

    /**
     * Teacher-facing preview entry: retains fullName alongside short displayName;
     * Pal fields are included only for ranks 1-3 and omitted via NON_NULL for ranks 4+.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record TeacherEntry(
            int rank,
            String fullName,
            String displayName,
            String palName,
            String palStyle,
            String palColor,
            String palAccessory,
            double score,
            double maxScore,
            double percentage,
            long durationSeconds,
            Instant submittedAt,
            boolean currentUser
    ) implements LeaderboardEntryDto {}
}
