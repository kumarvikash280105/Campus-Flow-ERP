package com.campusflow.erp.repository;

import com.campusflow.erp.entity.AssignmentSubmission;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, Long> {
    Optional<AssignmentSubmission> findByAssignmentIdAndStudentId(Long assignmentId, Long studentId);
    @EntityGraph(attributePaths = {"student", "student.user", "assignment"})
    List<AssignmentSubmission> findByAssignmentIdOrderBySubmittedAtDesc(Long assignmentId);
    List<AssignmentSubmission> findByStudentIdOrderBySubmittedAtDesc(Long studentId);
    void deleteByStudentId(Long studentId);
    void deleteByAssignmentId(Long assignmentId);

    @Modifying
    @Query("UPDATE AssignmentSubmission s SET s.evaluatedByTeacher = null WHERE s.evaluatedByTeacher.id = :teacherId")
    void clearEvaluatorReference(@Param("teacherId") Long teacherId);
}
