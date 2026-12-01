package com.campusflow.erp.repository;

import com.campusflow.erp.entity.ExamSchedule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ExamScheduleRepository extends JpaRepository<ExamSchedule, Long> {
    @EntityGraph(attributePaths = {"subject", "invigilator", "invigilator.user"})
    List<ExamSchedule> findByExaminationIdOrderByExamDateAscStartTimeAsc(Long examinationId);
    List<ExamSchedule> findByExamDate(LocalDate examDate);
    boolean existsByExaminationIdAndSubjectId(Long examinationId, Long subjectId);

    @Modifying
    @Query("UPDATE ExamSchedule e SET e.invigilator = null WHERE e.invigilator.id = :teacherId")
    void clearInvigilatorReference(@Param("teacherId") Long teacherId);
}
