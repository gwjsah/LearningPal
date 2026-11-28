package com.learningpal.dto;

import java.time.Instant;

/**
 * Payload for updating class-scoped assessment availability window and retake allowance.
 */
public record UpdateClassAssessmentSettingRequest(
        Instant availableFrom,
        Instant availableUntil,
        Boolean allowRetakes,
        Boolean locked
) {
    public UpdateClassAssessmentSettingRequest(
            Instant availableFrom,
            Instant availableUntil,
            Boolean allowRetakes
    ) {
        this(availableFrom, availableUntil, allowRetakes, null);
    }
}

