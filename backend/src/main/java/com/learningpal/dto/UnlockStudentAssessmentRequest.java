package com.learningpal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Request payload for an instructor reopening assessment access for an individual student.
 */
public record UnlockStudentAssessmentRequest(
        @NotNull(message = "Student ID is required")
        Long studentId,
        @Size(max = 255, message = "Reason must be 255 characters or fewer")
        String reason,
        Instant extendedUntil
) {}

