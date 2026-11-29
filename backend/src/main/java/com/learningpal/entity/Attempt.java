package com.learningpal.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * A student's test session on an assessment.
 * Records attempt number, start/submit timestamps, scores, and the class it was taken in.
 */
@Entity
@Table(name = "attempts")
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(name = "class_id")
    private Long classId; // Nullable for legacy rows; set for all new classroom attempts

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AttemptStatus status = AttemptStatus.IN_PROGRESS;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber = 1;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "total_score")
    private Double totalScore;

    @Column(name = "max_score")
    private Double maxScore;

    @Column(name = "tab_switch_count")
    private Integer tabSwitchCount = 0;

    @Column(name = "fullscreen_exit_count")
    private Integer fullscreenExitCount = 0;

    @Column(name = "paste_attempt_count")
    private Integer pasteAttemptCount = 0;

    @Column(name = "flagged")
    private Boolean flagged = false;

    @Column(name = "timed_out")
    private Boolean timedOut = false;

    public Attempt() {
    }

    public Attempt(User student, Assessment assessment) {
        this(student, assessment, 1);
    }

    public Attempt(User student, Assessment assessment, Integer attemptNumber) {
        this.student = student;
        this.assessment = assessment;
        this.attemptNumber = attemptNumber != null ? attemptNumber : 1;
        this.status = AttemptStatus.IN_PROGRESS;
        this.startedAt = Instant.now();
    }

    public Attempt(User student, Assessment assessment, Integer attemptNumber, Long classId) {
        this(student, assessment, attemptNumber);
        this.classId = classId;
    }

    @PrePersist
    protected void onCreate() {
        if (this.startedAt == null) {
            this.startedAt = Instant.now();
        }
        if (this.status == null) {
            this.status = AttemptStatus.IN_PROGRESS;
        }
        if (this.attemptNumber == null) {
            this.attemptNumber = 1;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getStudent() {
        return student;
    }

    public void setStudent(User student) {
        this.student = student;
    }

    public Assessment getAssessment() {
        return assessment;
    }

    public void setAssessment(Assessment assessment) {
        this.assessment = assessment;
    }

    public Long getClassId() {
        return classId;
    }

    public void setClassId(Long classId) {
        this.classId = classId;
    }

    public AttemptStatus getStatus() {
        return status;
    }

    public void setStatus(AttemptStatus status) {
        this.status = status;
    }

    public Integer getAttemptNumber() {
        return attemptNumber;
    }

    public void setAttemptNumber(Integer attemptNumber) {
        this.attemptNumber = attemptNumber;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Double getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(Double totalScore) {
        this.totalScore = totalScore;
    }

    public Double getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(Double maxScore) {
        this.maxScore = maxScore;
    }

    public int getTabSwitchCount() {
        return tabSwitchCount != null ? tabSwitchCount : 0;
    }

    public void setTabSwitchCount(int tabSwitchCount) {
        this.tabSwitchCount = Math.max(0, tabSwitchCount);
    }

    public int getFullscreenExitCount() {
        return fullscreenExitCount != null ? fullscreenExitCount : 0;
    }

    public void setFullscreenExitCount(int fullscreenExitCount) {
        this.fullscreenExitCount = Math.max(0, fullscreenExitCount);
    }

    public int getPasteAttemptCount() {
        return pasteAttemptCount != null ? pasteAttemptCount : 0;
    }

    public void setPasteAttemptCount(int pasteAttemptCount) {
        this.pasteAttemptCount = Math.max(0, pasteAttemptCount);
    }

    public int getTotalFocusViolations() {
        return getTabSwitchCount() + getFullscreenExitCount();
    }

    public boolean isFlagged() {
        return Boolean.TRUE.equals(flagged);
    }

    public void setFlagged(boolean flagged) {
        this.flagged = flagged;
    }

    public boolean isTimedOut() {
        return Boolean.TRUE.equals(timedOut);
    }

    public void setTimedOut(boolean timedOut) {
        this.timedOut = timedOut;
    }
}
