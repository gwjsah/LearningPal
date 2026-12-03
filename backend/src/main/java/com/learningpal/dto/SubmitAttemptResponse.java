package com.learningpal.dto;

public record SubmitAttemptResponse(
        Long attemptId,
        String message,
        boolean resultsReleased
) {
    public SubmitAttemptResponse(Long attemptId, String message) {
        this(attemptId, message, true);
    }
}

