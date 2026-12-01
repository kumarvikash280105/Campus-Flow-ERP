package com.campusflow.erp.repository;

import com.campusflow.erp.entity.StudentSubjectAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentSubjectAssignmentRepository extends JpaRepository<StudentSubjectAssignment, Long> {
    @EntityGraph(attributePaths = {"subject", "semester"})
    List<StudentSubjectAssignment> findByStudentIdOrderBySubjectCodeAsc(Long studentId);
    boolean existsByStudentIdAndSubjectIdAndAcademicYear(Long studentId, Long subjectId, String academicYear);
    List<StudentSubjectAssignment> findBySubjectId(Long subjectId);
    void deleteByStudentId(Long studentId);
}
