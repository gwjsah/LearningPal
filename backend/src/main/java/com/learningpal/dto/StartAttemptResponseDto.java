package com.learningpal.dto;

import java.time.Instant;
import java.util.List;

/**
 * Payload returned when starting or resuming an assessment attempt.
 */
public record StartAttemptResponseDto(
        Long attemptId,
        Long assessmentId,
        String assessmentTitle,
        String description,
        Integer attemptNumber,
        List<QuestionItemDto> questions,
        Instant startedAt,
        Integer timeLimitMinutes,
        boolean strictMode,
        int tabSwitchCount,
        int fullscreenExitCount,
        int pasteAttemptCount,
        boolean flagged
) {}
