package com.learningpal.dto;

import java.time.Instant;
import java.util.List;

public record AttemptResultDto(
        Long attemptId,
        Long assessmentId,
        String assessmentTitle,
        Double score,
        Double maxScore,
        Double percentage,
        Instant submittedAt,
        List<TopicBreakdownDto> topicBreakdowns,
        List<QuestionReviewDto> questionReviews,
        boolean awaitingTeacherGrading,
        int ungradedEssayCount,
        boolean resultsReleased,
        boolean showLeaderboard
) {
    public AttemptResultDto(
            Long attemptId,
            Long assessmentId,
            String assessmentTitle,
            Double score,
            Double maxScore,
            Double percentage,
            Instant submittedAt,
            List<TopicBreakdownDto> topicBreakdowns,
            List<QuestionReviewDto> questionReviews,
            boolean awaitingTeacherGrading,
            int ungradedEssayCount
    ) {
        this(attemptId, assessmentId, assessmentTitle, score, maxScore, percentage,
                submittedAt, topicBreakdowns, questionReviews, awaitingTeacherGrading, ungradedEssayCount,
                true, false);
    }

    public AttemptResultDto(
            Long attemptId,
            Long assessmentId,
            String assessmentTitle,
            Double score,
            Double maxScore,
            Double percentage,
            Instant submittedAt,
            List<TopicBreakdownDto> topicBreakdowns,
            List<QuestionReviewDto> questionReviews
    ) {
        this(attemptId, assessmentId, assessmentTitle, score, maxScore, percentage,
                submittedAt, topicBreakdowns, questionReviews, false, 0, true, false);
    }
}

