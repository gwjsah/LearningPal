package com.learningpal.repository;

import com.learningpal.entity.Assessment;
import com.learningpal.entity.Attempt;
import com.learningpal.entity.AttemptStatus;
import com.learningpal.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface AttemptRepository extends JpaRepository<Attempt, Long> {
    List<Attempt> findByStudent(User student);
    List<Attempt> findByStudentId(Long studentId);
    List<Attempt> findByStudentAndStatusOrderBySubmittedAtAsc(User student, AttemptStatus status);
    List<Attempt> findByStudentIdAndStatusOrderBySubmittedAtAsc(Long studentId, AttemptStatus status);
    List<Attempt> findByStudentIdAndClassIdAndStatusOrderBySubmittedAtAsc(Long studentId, Long classId, AttemptStatus status);
    List<Attempt> findByStudentAndClassIdAndStatusOrderBySubmittedAtAsc(User student, Long classId, AttemptStatus status);
    List<Attempt> findByAssessment(Assessment assessment);
    long countByAssessment(Assessment assessment);
    long countByAssessmentId(Long assessmentId);
    List<Attempt> findByStudentAndAssessmentOrderByAttemptNumberDesc(User student, Assessment assessment);
    long countByStudentIdAndAssessmentId(Long studentId, Long assessmentId);
    List<Attempt> findByClassId(Long classId);
    boolean existsByStudentIdAndClassIdAndStatusAndSubmittedAtAfter(Long studentId, Long classId, AttemptStatus status, Instant submittedAt);
    long countByStudentIdAndClassIdAndStatus(Long studentId, Long classId, AttemptStatus status);

    @org.springframework.data.jpa.repository.Query("SELECT a.student.id, COUNT(a) FROM Attempt a WHERE a.classId = :classId AND a.status = :status GROUP BY a.student.id")
    List<Object[]> countSubmittedAttemptsPerStudentInClass(
            @org.springframework.data.repository.query.Param("classId") Long classId,
            @org.springframework.data.repository.query.Param("status") AttemptStatus status
    );

    @org.springframework.data.jpa.repository.Query(
            "SELECT COUNT(a) > 0 FROM Attempt a " +
            "WHERE EXISTS (SELECT 1 FROM AssessmentQuestion aq WHERE aq.assessment = a.assessment AND aq.question = :question)")
    boolean existsAttemptReferencingQuestion(@org.springframework.data.repository.query.Param("question") com.learningpal.entity.Question question);

    @org.springframework.data.jpa.repository.Query(
            "SELECT a FROM Attempt a JOIN FETCH a.student " +
            "WHERE a.classId = :classId AND a.assessment.id = :assessmentId " +
            "AND a.status = com.learningpal.entity.AttemptStatus.SUBMITTED " +
            "ORDER BY a.attemptNumber ASC, a.submittedAt ASC, a.id ASC")
    List<Attempt> findSubmittedByClassIdAndAssessmentIdWithStudent(
            @org.springframework.data.repository.query.Param("classId") Long classId,
            @org.springframework.data.repository.query.Param("assessmentId") Long assessmentId
    );

    @org.springframework.data.jpa.repository.Query(
            "SELECT DISTINCT a.student.id FROM Attempt a " +
            "WHERE a.classId = :classId AND a.assessment.id = :assessmentId " +
            "AND a.status = com.learningpal.entity.AttemptStatus.SUBMITTED")
    List<Long> findDistinctSubmittedStudentIdsByClassIdAndAssessmentId(
            @org.springframework.data.repository.query.Param("classId") Long classId,
            @org.springframework.data.repository.query.Param("assessmentId") Long assessmentId
    );
}

