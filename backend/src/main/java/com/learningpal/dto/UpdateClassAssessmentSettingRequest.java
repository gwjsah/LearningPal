package com.learningpal.dto;

import java.time.Instant;

/**
 * Payload for updating class-scoped assessment availability window and retake allowance.
 */
public record UpdateClassAssessmentSettingRequest(
        Instant availableFrom,
        Instant availableUntil,
        Boolean allowRetakes,
        Boolean locked,
        String resultReleaseMode,
        Instant resultsReleaseAt,
        Boolean showLeaderboard
) {
    public UpdateClassAssessmentSettingRequest(
            Instant availableFrom,
            Instant availableUntil,
            Boolean allowRetakes
    ) {
        this(availableFrom, availableUntil, allowRetakes, null, null, null, null);
    }

    public UpdateClassAssessmentSettingRequest(
            Instant availableFrom,
            Instant availableUntil,
            Boolean allowRetakes,
            Boolean locked
    ) {
        this(availableFrom, availableUntil, allowRetakes, locked, null, null, null);
    }
}

