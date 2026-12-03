package com.learningpal.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Class-scoped schedule, availability window, and retake policy for an assessment.
 * Governs students enrolled in this specific class section.
 */
@Entity
@Table(
    name = "class_assessment_settings",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_class_assessment_setting", columnNames = {"class_id", "assessment_id"})
    }
)
public class ClassAssessmentSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", nullable = false)
    private ClassEntity classEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(name = "available_from")
    private Instant availableFrom;

    @Column(name = "available_until")
    private Instant availableUntil;

    @Column(name = "allow_retakes", nullable = false)
    private boolean allowRetakes = false;

    @Column(name = "locked")
    private Boolean locked = false;

    @Column(name = "result_release_mode", length = 20)
    private String resultReleaseMode = "IMMEDIATE";

    @Column(name = "results_release_at")
    private Instant resultsReleaseAt;

    @Column(name = "results_released")
    private Boolean resultsReleased = false;

    @Column(name = "show_leaderboard")
    private Boolean showLeaderboard = false;

    public ClassAssessmentSetting() {
    }

    public ClassAssessmentSetting(ClassEntity classEntity, Assessment assessment, Instant availableFrom, Instant availableUntil, boolean allowRetakes) {
        this(classEntity, assessment, availableFrom, availableUntil, allowRetakes, false);
    }

    public ClassAssessmentSetting(ClassEntity classEntity, Assessment assessment, Instant availableFrom, Instant availableUntil, boolean allowRetakes, boolean locked) {
        this.classEntity = classEntity;
        this.assessment = assessment;
        this.availableFrom = availableFrom;
        this.availableUntil = availableUntil;
        this.allowRetakes = allowRetakes;
        this.locked = locked;
    }

    public Long getId() {
        return id;
    }

    public ClassEntity getClassEntity() {
        return classEntity;
    }

    public void setClassEntity(ClassEntity classEntity) {
        this.classEntity = classEntity;
    }

    public Assessment getAssessment() {
        return assessment;
    }

    public void setAssessment(Assessment assessment) {
        this.assessment = assessment;
    }

    public Instant getAvailableFrom() {
        return availableFrom;
    }

    public void setAvailableFrom(Instant availableFrom) {
        this.availableFrom = availableFrom;
    }

    public Instant getAvailableUntil() {
        return availableUntil;
    }

    public void setAvailableUntil(Instant availableUntil) {
        this.availableUntil = availableUntil;
    }

    public boolean isAllowRetakes() {
        return allowRetakes;
    }

    public void setAllowRetakes(boolean allowRetakes) {
        this.allowRetakes = allowRetakes;
    }

    public boolean isLocked() {
        return Boolean.TRUE.equals(locked);
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public String getResultReleaseMode() {
        return resultReleaseMode != null ? resultReleaseMode : "IMMEDIATE";
    }

    public void setResultReleaseMode(String resultReleaseMode) {
        this.resultReleaseMode = (resultReleaseMode == null || resultReleaseMode.isBlank())
                ? "IMMEDIATE"
                : resultReleaseMode.trim().toUpperCase();
    }

    public Instant getResultsReleaseAt() {
        return resultsReleaseAt;
    }

    public void setResultsReleaseAt(Instant resultsReleaseAt) {
        this.resultsReleaseAt = resultsReleaseAt;
    }

    public boolean isResultsReleased() {
        return Boolean.TRUE.equals(resultsReleased);
    }

    public void setResultsReleased(boolean resultsReleased) {
        this.resultsReleased = resultsReleased;
    }

    public boolean isShowLeaderboard() {
        return Boolean.TRUE.equals(showLeaderboard);
    }

    public void setShowLeaderboard(boolean showLeaderboard) {
        this.showLeaderboard = showLeaderboard;
    }
}

