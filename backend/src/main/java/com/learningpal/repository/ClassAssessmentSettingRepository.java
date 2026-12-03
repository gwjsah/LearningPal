package com.learningpal.repository;

import com.learningpal.entity.Assessment;
import com.learningpal.entity.ClassAssessmentSetting;
import com.learningpal.entity.ClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClassAssessmentSettingRepository extends JpaRepository<ClassAssessmentSetting, Long> {
    Optional<ClassAssessmentSetting> findByClassEntityAndAssessment(ClassEntity classEntity, Assessment assessment);
    Optional<ClassAssessmentSetting> findByClassEntityIdAndAssessmentId(Long classId, Long assessmentId);
    List<ClassAssessmentSetting> findByClassEntity(ClassEntity classEntity);

    @Query("SELECT s FROM ClassAssessmentSetting s " +
            "WHERE s.classEntity.id = :classId " +
            "AND UPPER(s.resultReleaseMode) = 'SCHEDULED' " +
            "AND (s.resultsReleased IS NULL OR s.resultsReleased = false) " +
            "AND s.resultsReleaseAt IS NOT NULL " +
            "AND s.resultsReleaseAt <= :now")
    List<ClassAssessmentSetting> findPendingScheduledReleasesForClass(
            @Param("classId") Long classId,
            @Param("now") Instant now
    );
}

