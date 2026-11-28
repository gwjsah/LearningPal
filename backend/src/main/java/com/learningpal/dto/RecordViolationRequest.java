package com.learningpal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload sent by the student client when an assessment integrity violation occurs.
 * Allowed types: TAB_SWITCH, FULLSCREEN_EXIT, PASTE_ATTEMPT.
 */
public record RecordViolationRequest(
        @NotBlank(message = "Violation type is required")
        @Size(max = 32, message = "Violation type is too long")
        String type
) {}
