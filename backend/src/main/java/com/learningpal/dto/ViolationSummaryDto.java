package com.learningpal.dto;

/**
 * Server-persisted integrity violation summary for an assessment attempt.
 */
public record ViolationSummaryDto(
        Long attemptId,
        int tabSwitchCount,
        int fullscreenExitCount,
        int pasteAttemptCount,
        int totalFocusViolations,
        boolean flagged
) {}
